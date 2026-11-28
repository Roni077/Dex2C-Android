//! High-speed SIMD RegexSet filter rule evaluator for Dex2C Studio.
//! Single shared implementation powering both `nativeFilterMethods` and `nativeFilterClassesAndMethods`.

use crate::parser::DexFile;
use regex::{Regex, RegexSet};
use std::collections::HashSet;

pub struct CompiledFilter {
    pub exact_matches: HashSet<String>,
    pub includes_set: Option<RegexSet>,
    pub includes_fallback: Vec<Regex>,
    pub excludes_set: Option<RegexSet>,
    pub excludes_fallback: Vec<Regex>,
    pub allow_init: bool,
    pub skip_synthetic: bool,
    pub invalid_rules: Vec<String>,
    pub has_include_rule: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FilterMatchResult {
    pub matched_classes: Vec<i32>,
    pub matched_methods: Vec<i32>,
    pub invalid_rules: Vec<String>,
}

fn compile_pattern_list(patterns: &[&str], invalid_out: &mut Vec<String>, prefix: &str) -> (Option<RegexSet>, Vec<Regex>) {
    let mut valid_patterns = Vec::with_capacity(patterns.len());
    let mut compiled_singletons = Vec::new();
    for pat in patterns {
        match Regex::new(pat) {
            Ok(re) => {
                valid_patterns.push(*pat);
                compiled_singletons.push(re);
            }
            Err(_) => {
                invalid_out.push(format!("{}{}", prefix, pat));
            }
        }
    }

    if valid_patterns.is_empty() {
        return (None, Vec::new());
    }

    match RegexSet::new(&valid_patterns) {
        Ok(set) => (Some(set), Vec::new()),
        Err(_) => (None, compiled_singletons),
    }
}

impl CompiledFilter {
    pub fn new(rules: &[&str], allow_init: bool, skip_synthetic: bool) -> Self {
        let mut exact_matches = HashSet::new();
        let mut include_patterns = Vec::new();
        let mut exclude_patterns = Vec::new();
        let mut invalid_rules = Vec::new();
        let mut has_include_rule = false;

        for raw_line in rules {
            let line = raw_line.trim();
            if line.is_empty() || line.starts_with('#') {
                continue;
            }
            if let Some(stripped) = line.strip_prefix('!') {
                let pattern = stripped.trim();
                if !pattern.is_empty() {
                    exclude_patterns.push(pattern);
                }
            } else if let Some(stripped) = line.strip_prefix('=') {
                let pattern = stripped.trim();
                if !pattern.is_empty() {
                    exact_matches.insert(pattern.to_string());
                }
            } else {
                has_include_rule = true;
                include_patterns.push(line);
            }
        }

        let (includes_set, includes_fallback) =
            compile_pattern_list(&include_patterns, &mut invalid_rules, "");
        let (excludes_set, excludes_fallback) =
            compile_pattern_list(&exclude_patterns, &mut invalid_rules, "!");

        Self {
            exact_matches,
            includes_set,
            includes_fallback,
            excludes_set,
            excludes_fallback,
            allow_init,
            skip_synthetic,
            invalid_rules,
            has_include_rule,
        }
    }

    #[inline]
    pub fn matches(&self, class_desc: &str, method_name: &str, is_init: bool, access_flags: u32) -> bool {
        if !self.allow_init && is_init {
            return false;
        }

        // Mirror Kotlin DexEncodedMethod.isCoroutineOrSyntheticArtifact:
        // ACC_SYNTHETIC = 0x1000, ACC_BRIDGE = 0x0040
        if self.skip_synthetic && is_coroutine_or_synthetic_artifact(class_desc, method_name, access_flags) {
            return false;
        }

        let mut target = String::with_capacity(class_desc.len() + method_name.len() + 3);
        target.push_str(class_desc);
        target.push_str("->");
        target.push_str(method_name);
        target.push('(');

        let mut dcc_target = String::with_capacity(class_desc.len() + method_name.len() + 1);
        dcc_target.push_str(class_desc);
        dcc_target.push_str(method_name);
        dcc_target.push('(');

        let java_form = to_java_name(class_desc);
        let mut java_target = String::with_capacity(java_form.len() + method_name.len() + 2);
        java_target.push_str(&java_form);
        java_target.push('.');
        java_target.push_str(method_name);

        let dcc_no_l = dcc_target.strip_prefix('L').unwrap_or(&dcc_target);

        if let Some(ref exc) = self.excludes_set {
            if exc.is_match(&target)
                || exc.is_match(&dcc_target)
                || exc.is_match(dcc_no_l)
                || exc.is_match(&java_target)
            {
                return false;
            }
        } else if !self.excludes_fallback.is_empty() {
            if self.excludes_fallback.iter().any(|re| {
                re.is_match(&target)
                    || re.is_match(&dcc_target)
                    || re.is_match(dcc_no_l)
                    || re.is_match(&java_target)
            }) {
                return false;
            }
        }

        if !self.exact_matches.is_empty() {
            if self.exact_matches.contains(&target)
                || self.exact_matches.contains(&dcc_target)
                || self.exact_matches.contains(dcc_no_l)
                || self.exact_matches.contains(&java_target)
                || self.exact_matches.iter().any(|m| {
                    target.starts_with(m)
                        || dcc_target.starts_with(m)
                        || dcc_no_l.starts_with(m)
                        || m.starts_with(&dcc_target)
                        || m.starts_with(dcc_no_l)
                        || m.starts_with(&target)
                })
            {
                return true;
            }
        }

        if let Some(ref inc) = self.includes_set {
            inc.is_match(&target)
                || inc.is_match(&dcc_target)
                || inc.is_match(dcc_no_l)
                || inc.is_match(&java_target)
        } else if !self.includes_fallback.is_empty() {
            self.includes_fallback.iter().any(|re| {
                re.is_match(&target)
                    || re.is_match(&dcc_target)
                    || re.is_match(dcc_no_l)
                    || re.is_match(&java_target)
            })
        } else {
            self.exact_matches.is_empty() && !self.has_include_rule
        }
    }
}

#[inline]
pub fn is_coroutine_or_synthetic_artifact(
    class_desc: &str,
    method_name: &str,
    access_flags: u32,
) -> bool {
    (access_flags & 0x1000) != 0
        || (access_flags & 0x0040) != 0
        || method_name == "<clinit>"
        || method_name == "invokeSuspend"
        || class_desc.contains("$$ExternalSyntheticLambda")
        || class_desc.contains("ComposableSingletons$")
        || class_desc.starts_with("L_COROUTINE/")
}

#[inline]
pub fn to_java_name(desc: &str) -> String {
    let s = desc.strip_prefix('L').unwrap_or(desc);
    let s = s.strip_suffix(';').unwrap_or(s);
    s.replace('/', ".")
}

pub fn evaluate_dex_methods_and_classes(
    dex: &DexFile,
    rules: &[&str],
    allow_init: bool,
    skip_synthetic: bool,
) -> FilterMatchResult {
    let filter = CompiledFilter::new(rules, allow_init, skip_synthetic);
    let mut matched_classes = Vec::with_capacity(256);
    let mut matched_methods = Vec::with_capacity(1024);
    let mut last_matched_class_def = u32::MAX;

    dex.for_each_method(|m| {
        if m.code_off > 0 && filter.matches(m.class_desc, m.method_name, m.is_init, m.access_flags) {
            matched_methods.push(m.method_idx as i32);
            if m.class_def_idx != last_matched_class_def {
                matched_classes.push(m.class_def_idx as i32);
                last_matched_class_def = m.class_def_idx;
            }
        }
    });

    FilterMatchResult {
        matched_classes,
        matched_methods,
        invalid_rules: filter.invalid_rules,
    }
}

pub fn evaluate_dex_methods(
    dex: &DexFile,
    rules: &[&str],
    allow_init: bool,
    skip_synthetic: bool,
) -> Vec<i32> {
    evaluate_dex_methods_and_classes(dex, rules, allow_init, skip_synthetic).matched_methods
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_invalid_rule_does_not_drop_valid_includes() {
        let rules = ["[unclosed", "^Lcom/example/keep/.*"];
        let compiled = CompiledFilter::new(&rules, false, true);
        assert_eq!(compiled.invalid_rules, vec!["[unclosed".to_string()]);
        assert!(compiled.matches("Lcom/example/keep/Main;", "run", false, 0x1));
        assert!(!compiled.matches("Lcom/other/Foo;", "bar", false, 0x1));
    }

    #[test]
    fn test_only_invalid_include_does_not_match_everything() {
        let rules = ["[broken"];
        let compiled = CompiledFilter::new(&rules, false, true);
        assert_eq!(compiled.invalid_rules, vec!["[broken".to_string()]);
        assert!(!compiled.matches("Lcom/example/Any;", "run", false, 0x1));
    }

    #[test]
    fn test_comments_only_acts_as_catch_all() {
        let rules = ["# comment only", ""];
        let compiled = CompiledFilter::new(&rules, false, true);
        assert!(compiled.invalid_rules.is_empty());
        assert!(compiled.matches("Lcom/example/Any;", "run", false, 0x1));
    }

    #[test]
    fn test_skip_synthetic_parity_with_kotlin_filter_engine() {
        let rules = [".*"];
        let skip = CompiledFilter::new(&rules, false, true);
        let keep = CompiledFilter::new(&rules, false, false);

        assert!(!skip.matches("Lcom/example/Foo;", "<clinit>", false, 0x0008));
        assert!(keep.matches("Lcom/example/Foo;", "<clinit>", false, 0x0008));

        assert!(!skip.matches("Lcom/example/Foo;", "bridgeMethod", false, 0x0040));
        assert!(keep.matches("Lcom/example/Foo;", "bridgeMethod", false, 0x0040));

        assert!(!skip.matches("Lcom/example/Foo$1;", "invokeSuspend", false, 0x0001));
        assert!(keep.matches("Lcom/example/Foo$1;", "invokeSuspend", false, 0x0001));

        assert!(!skip.matches("Lcom/example/Foo$$ExternalSyntheticLambda0;", "run", false, 0x0001));
        assert!(keep.matches("Lcom/example/Foo$$ExternalSyntheticLambda0;", "run", false, 0x0001));

        assert!(!skip.matches("Lcom/example/ComposableSingletons$MainKt;", "invoke", false, 0x0001));
        assert!(keep.matches("Lcom/example/ComposableSingletons$MainKt;", "invoke", false, 0x0001));

        assert!(!skip.matches("L_COROUTINE/ArtificialStackFrames;", "read", false, 0x0001));
        assert!(keep.matches("L_COROUTINE/ArtificialStackFrames;", "read", false, 0x0001));
    }
}
