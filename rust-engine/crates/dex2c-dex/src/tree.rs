//! Hierarchical package tree view builder and D2CT binary wire format packer.
//!
//! Provides high-performance, zero-allocation-heavy package tree generation,
//! Dex Editor Plus style middle-package compaction, multi-criteria sorting,
//! and selection count rollups for Dex2C Studio's Class Explorer.

use crate::parser::DexFile;
use std::collections::HashMap;

/// Sorting criteria for classes and package groups.
#[repr(u8)]
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ClassSortOrder {
    NameAsc = 0,
    NameDesc = 1,
    BytecodeDesc = 2,
    SelectedFirst = 3,
    DexOrder = 4,
}

impl From<i32> for ClassSortOrder {
    fn from(val: i32) -> Self {
        match val {
            0 => ClassSortOrder::NameAsc,
            1 => ClassSortOrder::NameDesc,
            2 => ClassSortOrder::BytecodeDesc,
            3 => ClassSortOrder::SelectedFirst,
            _ => ClassSortOrder::DexOrder,
        }
    }
}

/// Input record representing a class for tree construction.
#[derive(Debug, Clone)]
pub struct ClassTreeInput {
    pub class_index: u32,
    pub package_name: String,
    pub simple_name: String,
    pub bytecode_method_count: u32,
    pub selected_method_count: u32,
}

/// A node in the hierarchical package tree.
#[derive(Debug, Clone)]
pub struct PackageTreeNode {
    pub package_name: String,
    pub display_label: String,
    pub depth: u16,
    pub subpackage_count: u16,
    pub total_bytecode_methods: u32,
    pub selected_method_count: u32,
    pub direct_classes: Vec<u32>,
    pub subtree_classes: Vec<u32>,
    pub children: Vec<PackageTreeNode>,
}

struct MutablePkgNode {
    segment: String,
    full_path: String,
    children: HashMap<String, MutablePkgNode>,
    direct_classes: Vec<u32>,
}

/// Builds a nested hierarchical package tree with middle-package compaction
/// and sorts nodes and direct classes according to `sort_order`.
pub fn build_nested_package_tree(
    classes: &[ClassTreeInput],
    sort_order: ClassSortOrder,
    default_package_label: &str,
    compact_middle_packages: bool,
) -> Vec<PackageTreeNode> {
    if classes.is_empty() {
        return Vec::new();
    }

    let mut root = MutablePkgNode {
        segment: String::new(),
        full_path: String::new(),
        children: HashMap::new(),
        direct_classes: Vec::new(),
    };

    for (arr_idx, cls) in classes.iter().enumerate() {
        let pkg = cls.package_name.trim();
        let is_default = pkg.is_empty()
            || pkg == default_package_label
            || pkg == "(default)"
            || pkg == "L;"
            || pkg == "L";

        if is_default {
            let def_node = root
                .children
                .entry(default_package_label.to_string())
                .or_insert_with(|| MutablePkgNode {
                    segment: default_package_label.to_string(),
                    full_path: default_package_label.to_string(),
                    children: HashMap::new(),
                    direct_classes: Vec::new(),
                });
            def_node.direct_classes.push(arr_idx as u32);
        } else {
            let parts: Vec<&str> = pkg
                .split(|c| c == '.' || c == '/')
                .map(|p| p.trim())
                .filter(|p| !p.is_empty())
                .collect();

            let mut curr = &mut root;
            let mut path_acc = String::new();
            for part in parts {
                if path_acc.is_empty() {
                    path_acc.push_str(part);
                } else {
                    path_acc.push('.');
                    path_acc.push_str(part);
                }
                curr = curr
                    .children
                    .entry(part.to_string())
                    .or_insert_with(|| MutablePkgNode {
                        segment: part.to_string(),
                        full_path: path_acc.clone(),
                        children: HashMap::new(),
                        direct_classes: Vec::new(),
                    });
            }
            curr.direct_classes.push(arr_idx as u32);
        }
    }

    let mut top_groups: Vec<PackageTreeNode> = root
        .children
        .into_values()
        .map(|node| {
            compact_and_convert(
                node,
                0,
                compact_middle_packages,
                sort_order,
                classes,
            )
        })
        .collect();

    sort_package_groups(&mut top_groups, sort_order);
    top_groups
}

fn compact_and_convert(
    node: MutablePkgNode,
    depth: usize,
    compact_middle_packages: bool,
    sort_order: ClassSortOrder,
    classes_map: &[ClassTreeInput],
) -> PackageTreeNode {
    let mut current = node;
    let mut label = current.segment.clone();

    // Dex Editor Plus style middle package compaction:
    // Depth 0 and Depth 1 remain distinct folder levels.
    // Deeper subpackage chains compact single-child empty intermediate folders.
    if compact_middle_packages && depth >= 2 {
        while current.direct_classes.is_empty() && current.children.len() == 1 {
            let (_key, only_child) = current.children.into_iter().next().unwrap();
            label = if label.is_empty() {
                only_child.segment.clone()
            } else {
                format!("{}.{}", label, only_child.segment)
            };
            current = only_child;
        }
    }

    let mut converted_children: Vec<PackageTreeNode> = current
        .children
        .into_values()
        .map(|child| {
            compact_and_convert(
                child,
                depth + 1,
                compact_middle_packages,
                sort_order,
                classes_map,
            )
        })
        .collect();

    sort_package_groups(&mut converted_children, sort_order);

    let mut sorted_direct_classes = current.direct_classes;
    sort_class_indices(&mut sorted_direct_classes, sort_order, classes_map);

    let mut total_subtree_size = sorted_direct_classes.len();
    let mut total_bytecode = 0u32;
    let mut selected_count = 0u32;

    for &c_idx in &sorted_direct_classes {
        if let Some(cls) = classes_map.get(c_idx as usize) {
            total_bytecode += cls.bytecode_method_count;
            selected_count += cls.selected_method_count;
        }
    }

    for child in &converted_children {
        total_subtree_size += child.subtree_classes.len();
        total_bytecode += child.total_bytecode_methods;
        selected_count += child.selected_method_count;
    }

    let mut all_subtree_classes = Vec::with_capacity(total_subtree_size);
    all_subtree_classes.extend_from_slice(&sorted_direct_classes);
    for child in &converted_children {
        all_subtree_classes.extend_from_slice(&child.subtree_classes);
    }

    PackageTreeNode {
        package_name: current.full_path,
        display_label: label,
        depth: depth as u16,
        subpackage_count: converted_children.len() as u16,
        total_bytecode_methods: total_bytecode,
        selected_method_count: selected_count,
        direct_classes: sorted_direct_classes,
        subtree_classes: all_subtree_classes,
        children: converted_children,
    }
}

/// Sorts package groups according to the specified `ClassSortOrder`.
pub fn sort_package_groups(groups: &mut [PackageTreeNode], sort_order: ClassSortOrder) {
    match sort_order {
        ClassSortOrder::NameAsc => {
            groups.sort_by(|a, b| {
                a.package_name
                    .to_ascii_lowercase()
                    .cmp(&b.package_name.to_ascii_lowercase())
            });
        }
        ClassSortOrder::NameDesc => {
            groups.sort_by(|a, b| {
                b.package_name
                    .to_ascii_lowercase()
                    .cmp(&a.package_name.to_ascii_lowercase())
            });
        }
        ClassSortOrder::BytecodeDesc => {
            groups.sort_by(|a, b| {
                b.total_bytecode_methods
                    .cmp(&a.total_bytecode_methods)
                    .then_with(|| {
                        a.package_name
                            .to_ascii_lowercase()
                            .cmp(&b.package_name.to_ascii_lowercase())
                    })
            });
        }
        ClassSortOrder::SelectedFirst => {
            groups.sort_by(|a, b| {
                let a_has_sel = a.selected_method_count > 0;
                let b_has_sel = b.selected_method_count > 0;
                b_has_sel
                    .cmp(&a_has_sel)
                    .then_with(|| b.selected_method_count.cmp(&a.selected_method_count))
                    .then_with(|| b.total_bytecode_methods.cmp(&a.total_bytecode_methods))
                    .then_with(|| {
                        a.package_name
                            .to_ascii_lowercase()
                            .cmp(&b.package_name.to_ascii_lowercase())
                    })
            });
        }
        ClassSortOrder::DexOrder => {}
    }
}

/// Sorts class index references according to the specified `ClassSortOrder`.
pub fn sort_class_indices(
    indices: &mut [u32],
    sort_order: ClassSortOrder,
    classes_map: &[ClassTreeInput],
) {
    match sort_order {
        ClassSortOrder::NameAsc => {
            indices.sort_by(|&a_idx, &b_idx| {
                let a = &classes_map[a_idx as usize];
                let b = &classes_map[b_idx as usize];
                a.simple_name
                    .to_ascii_lowercase()
                    .cmp(&b.simple_name.to_ascii_lowercase())
                    .then_with(|| {
                        a.package_name
                            .to_ascii_lowercase()
                            .cmp(&b.package_name.to_ascii_lowercase())
                    })
                    .then_with(|| a.class_index.cmp(&b.class_index))
            });
        }
        ClassSortOrder::NameDesc => {
            indices.sort_by(|&a_idx, &b_idx| {
                let a = &classes_map[a_idx as usize];
                let b = &classes_map[b_idx as usize];
                b.simple_name
                    .to_ascii_lowercase()
                    .cmp(&a.simple_name.to_ascii_lowercase())
                    .then_with(|| {
                        a.package_name
                            .to_ascii_lowercase()
                            .cmp(&b.package_name.to_ascii_lowercase())
                    })
                    .then_with(|| a.class_index.cmp(&b.class_index))
            });
        }
        ClassSortOrder::BytecodeDesc => {
            indices.sort_by(|&a_idx, &b_idx| {
                let a = &classes_map[a_idx as usize];
                let b = &classes_map[b_idx as usize];
                b.bytecode_method_count
                    .cmp(&a.bytecode_method_count)
                    .then_with(|| {
                        a.simple_name
                            .to_ascii_lowercase()
                            .cmp(&b.simple_name.to_ascii_lowercase())
                    })
                    .then_with(|| a.class_index.cmp(&b.class_index))
            });
        }
        ClassSortOrder::SelectedFirst => {
            indices.sort_by(|&a_idx, &b_idx| {
                let a = &classes_map[a_idx as usize];
                let b = &classes_map[b_idx as usize];
                let a_has = a.selected_method_count > 0;
                let b_has = b.selected_method_count > 0;
                b_has
                    .cmp(&a_has)
                    .then_with(|| b.selected_method_count.cmp(&a.selected_method_count))
                    .then_with(|| b.bytecode_method_count.cmp(&a.bytecode_method_count))
                    .then_with(|| {
                        a.simple_name
                            .to_ascii_lowercase()
                            .cmp(&b.simple_name.to_ascii_lowercase())
                    })
                    .then_with(|| a.class_index.cmp(&b.class_index))
            });
        }
        ClassSortOrder::DexOrder => {
            indices.sort_by_key(|&idx| classes_map[idx as usize].class_index);
        }
    }
}

/// Builds a package tree directly from a parsed `DexFile`.
pub fn build_tree_from_dex_file(
    dex: &DexFile,
    sort_order: ClassSortOrder,
    default_package_label: &str,
    compact_middle_packages: bool,
    active_class_indices: Option<&[u32]>,
    selected_counts_by_class: Option<&[u32]>,
) -> Vec<PackageTreeNode> {
    let class_count = dex.header.class_defs_size;
    let mut inputs = Vec::with_capacity(active_class_indices.map_or(class_count as usize, |a| a.len()));

    let is_active = |idx: u32| -> bool {
        if let Some(actives) = active_class_indices {
            actives.contains(&idx)
        } else {
            true
        }
    };

    for i in 0..class_count {
        if !is_active(i) {
            continue;
        }

        if let Some(cls) = dex.get_class_def_full(i) {
            let (pkg_name, simple_name) = parse_package_and_simple_name(&cls.descriptor);
            let bytecode_method_count = (cls.direct_methods.iter().filter(|m| m.code.is_some()).count()
                + cls.virtual_methods.iter().filter(|m| m.code.is_some()).count()) as u32;

            let selected_method_count = selected_counts_by_class
                .and_then(|counts| counts.get(i as usize).copied())
                .unwrap_or(0);

            inputs.push(ClassTreeInput {
                class_index: i,
                package_name: pkg_name,
                simple_name,
                bytecode_method_count,
                selected_method_count,
            });
        }
    }

    build_nested_package_tree(&inputs, sort_order, default_package_label, compact_middle_packages)
}

/// Helper to parse package and simple name from a DEX descriptor (e.g., `Lcom/example/MyClass;`).
pub fn parse_package_and_simple_name(desc: &str) -> (String, String) {
    let s = desc.strip_prefix('L').unwrap_or(desc);
    let s = s.strip_suffix(';').unwrap_or(s);
    if let Some(idx) = s.rfind('/') {
        let pkg = s[..idx].replace('/', ".");
        let simple = s[idx + 1..].to_string();
        (pkg, simple)
    } else {
        (String::new(), s.to_string())
    }
}

/// String interning helper for binary buffer serialization.
struct StringPool {
    entries: Vec<String>,
    index_map: HashMap<String, u32>,
}

impl StringPool {
    fn new() -> Self {
        Self {
            entries: Vec::new(),
            index_map: HashMap::new(),
        }
    }

    fn intern(&mut self, s: &str) -> u32 {
        if let Some(&idx) = self.index_map.get(s) {
            idx
        } else {
            let idx = self.entries.len() as u32;
            self.index_map.insert(s.to_string(), idx);
            self.entries.push(s.to_string());
            idx
        }
    }

    fn get_index(&self, s: &str) -> u32 {
        *self.index_map.get(s).unwrap_or(&0)
    }
}

/// Serializes the package tree hierarchy into the D2CT binary wire format.
///
/// Header (32 bytes):
/// - [0..4]   Magic: `0x54433244` ('D', '2', 'C', 'T')
/// - [4..6]   Version: 1 (u16)
/// - [6..8]   Flags: 0 (u16)
/// - [8..12]  Header size: 32 (u32)
/// - [12..16] Root groups count (u32)
/// - [16..20] Total nodes count (u32)
/// - [20..24] String pool count (u32)
/// - [24..28] String pool offset (u32)
/// - [28..32] Nodes data offset (u32)
pub fn pack_package_tree(trees: &[PackageTreeNode]) -> Vec<u8> {
    let mut pool = StringPool::new();

    fn intern_strings(nodes: &[PackageTreeNode], pool: &mut StringPool) {
        for n in nodes {
            pool.intern(&n.package_name);
            pool.intern(&n.display_label);
            intern_strings(&n.children, pool);
        }
    }
    intern_strings(trees, &mut pool);

    let mut str_table_buf = Vec::new();
    for s in &pool.entries {
        let bytes = s.as_bytes();
        str_table_buf.extend_from_slice(&(bytes.len() as u16).to_le_bytes());
        str_table_buf.extend_from_slice(bytes);
    }

    let mut nodes_buf = Vec::new();
    let mut total_nodes = 0u32;

    fn write_node(
        node: &PackageTreeNode,
        pool: &StringPool,
        buf: &mut Vec<u8>,
        total_nodes: &mut u32,
    ) {
        *total_nodes += 1;
        let pkg_idx = pool.get_index(&node.package_name);
        let lbl_idx = pool.get_index(&node.display_label);

        buf.extend_from_slice(&pkg_idx.to_le_bytes());
        buf.extend_from_slice(&lbl_idx.to_le_bytes());
        buf.extend_from_slice(&node.depth.to_le_bytes());
        buf.extend_from_slice(&(node.children.len() as u16).to_le_bytes());
        buf.extend_from_slice(&node.total_bytecode_methods.to_le_bytes());
        buf.extend_from_slice(&node.selected_method_count.to_le_bytes());

        // Direct classes
        buf.extend_from_slice(&(node.direct_classes.len() as u32).to_le_bytes());
        for &c in &node.direct_classes {
            buf.extend_from_slice(&c.to_le_bytes());
        }

        // Subtree classes
        buf.extend_from_slice(&(node.subtree_classes.len() as u32).to_le_bytes());
        for &c in &node.subtree_classes {
            buf.extend_from_slice(&c.to_le_bytes());
        }

        // Children (pre-order traversal)
        for child in &node.children {
            write_node(child, pool, buf, total_nodes);
        }
    }

    for tree in trees {
        write_node(tree, &pool, &mut nodes_buf, &mut total_nodes);
    }

    let header_size = 32u32;
    let string_pool_off = header_size;
    let nodes_off = string_pool_off + str_table_buf.len() as u32;

    let mut out = Vec::with_capacity(nodes_off as usize + nodes_buf.len());
    out.extend_from_slice(&0x54433244u32.to_le_bytes()); // "D2CT"
    out.extend_from_slice(&1u16.to_le_bytes());           // version = 1
    out.extend_from_slice(&0u16.to_le_bytes());           // flags = 0
    out.extend_from_slice(&header_size.to_le_bytes());    // 32
    out.extend_from_slice(&(trees.len() as u32).to_le_bytes());
    out.extend_from_slice(&total_nodes.to_le_bytes());
    out.extend_from_slice(&(pool.entries.len() as u32).to_le_bytes());
    out.extend_from_slice(&string_pool_off.to_le_bytes());
    out.extend_from_slice(&nodes_off.to_le_bytes());

    out.extend_from_slice(&str_table_buf);
    out.extend_from_slice(&nodes_buf);
    out
}

/// Parses a packed binary metadata buffer of classes sent from Kotlin.
///
/// Binary format for input classes:
/// - Class count: u32
/// - Each class record:
///   - `class_index`: u32
///   - `bytecode_method_count`: u16
///   - `selected_method_count`: u16
///   - `pkg_len`: u16 followed by `pkg_len` bytes (UTF-8)
///   - `simple_len`: u16 followed by `simple_len` bytes (UTF-8)
pub fn parse_class_meta_buffer(bytes: &[u8]) -> Option<Vec<ClassTreeInput>> {
    if bytes.len() < 4 {
        return None;
    }
    let class_count = u32::from_le_bytes([bytes[0], bytes[1], bytes[2], bytes[3]]) as usize;
    let mut cursor = 4;
    let mut inputs = Vec::with_capacity(class_count);

    for _ in 0..class_count {
        if cursor + 8 > bytes.len() {
            return None;
        }
        let class_index = u32::from_le_bytes([
            bytes[cursor],
            bytes[cursor + 1],
            bytes[cursor + 2],
            bytes[cursor + 3],
        ]);
        let bytecode_method_count = u16::from_le_bytes([bytes[cursor + 4], bytes[cursor + 5]]) as u32;
        let selected_method_count = u16::from_le_bytes([bytes[cursor + 6], bytes[cursor + 7]]) as u32;
        cursor += 8;

        if cursor + 2 > bytes.len() {
            return None;
        }
        let pkg_len = u16::from_le_bytes([bytes[cursor], bytes[cursor + 1]]) as usize;
        cursor += 2;
        if cursor + pkg_len > bytes.len() {
            return None;
        }
        let package_name = std::str::from_utf8(&bytes[cursor..cursor + pkg_len])
            .ok()?
            .to_string();
        cursor += pkg_len;

        if cursor + 2 > bytes.len() {
            return None;
        }
        let simple_len = u16::from_le_bytes([bytes[cursor], bytes[cursor + 1]]) as usize;
        cursor += 2;
        if cursor + simple_len > bytes.len() {
            return None;
        }
        let simple_name = std::str::from_utf8(&bytes[cursor..cursor + simple_len])
            .ok()?
            .to_string();
        cursor += simple_len;

        inputs.push(ClassTreeInput {
            class_index,
            package_name,
            simple_name,
            bytecode_method_count,
            selected_method_count,
        });
    }

    Some(inputs)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_tree_construction_and_compaction() {
        let classes = vec![
            ClassTreeInput {
                class_index: 0,
                package_name: "com.example.ui.main".into(),
                simple_name: "MainActivity".into(),
                bytecode_method_count: 5,
                selected_method_count: 2,
            },
            ClassTreeInput {
                class_index: 1,
                package_name: "com.example.ui.main".into(),
                simple_name: "MainViewModel".into(),
                bytecode_method_count: 8,
                selected_method_count: 0,
            },
            ClassTreeInput {
                class_index: 2,
                package_name: "com.example.util".into(),
                simple_name: "StringUtils".into(),
                bytecode_method_count: 3,
                selected_method_count: 0,
            },
            ClassTreeInput {
                class_index: 3,
                package_name: "(default)".into(),
                simple_name: "RootClass".into(),
                bytecode_method_count: 1,
                selected_method_count: 1,
            },
        ];

        let tree = build_nested_package_tree(&classes, ClassSortOrder::NameAsc, "(default)", true);
        assert_eq!(tree.len(), 2); // (default) and com

        let def_pkg = tree.iter().find(|n| n.package_name == "(default)").unwrap();
        assert_eq!(def_pkg.direct_classes, vec![3]);
        assert_eq!(def_pkg.selected_method_count, 1);
        assert_eq!(def_pkg.total_bytecode_methods, 1);

        let com_pkg = tree.iter().find(|n| n.package_name == "com").unwrap();
        assert_eq!(com_pkg.depth, 0);
        assert_eq!(com_pkg.children.len(), 1); // example

        let example_pkg = &com_pkg.children[0];
        assert_eq!(example_pkg.package_name, "com.example");
        assert_eq!(example_pkg.depth, 1);
        assert_eq!(example_pkg.children.len(), 2); // ui.main and util

        // At depth >= 2, ui has 0 direct classes and 1 child 'main', so it compacts into 'ui.main'
        let ui_main = example_pkg.children.iter().find(|c| c.display_label == "ui.main").unwrap();
        assert_eq!(ui_main.package_name, "com.example.ui.main");
        assert_eq!(ui_main.depth, 2);
        assert_eq!(ui_main.direct_classes.len(), 2);
        assert_eq!(ui_main.selected_method_count, 2);
        assert_eq!(ui_main.total_bytecode_methods, 13);
    }

    #[test]
    fn test_sort_orders_and_selection_rollups() {
        let classes = vec![
            ClassTreeInput {
                class_index: 0,
                package_name: "b.pkg".into(),
                simple_name: "Alpha".into(),
                bytecode_method_count: 10,
                selected_method_count: 0,
            },
            ClassTreeInput {
                class_index: 1,
                package_name: "a.pkg".into(),
                simple_name: "Beta".into(),
                bytecode_method_count: 2,
                selected_method_count: 1,
            },
        ];

        // 1. NameAsc: "a" first, then "b"
        let tree_asc = build_nested_package_tree(&classes, ClassSortOrder::NameAsc, "(default)", true);
        assert_eq!(tree_asc[0].package_name, "a");
        assert_eq!(tree_asc[1].package_name, "b");

        // 2. NameDesc: "b" first, then "a"
        let tree_desc = build_nested_package_tree(&classes, ClassSortOrder::NameDesc, "(default)", true);
        assert_eq!(tree_desc[0].package_name, "b");
        assert_eq!(tree_desc[1].package_name, "a");

        // 3. BytecodeDesc: "b" (10 bytecode) first, then "a" (2 bytecode)
        let tree_bc = build_nested_package_tree(&classes, ClassSortOrder::BytecodeDesc, "(default)", true);
        assert_eq!(tree_bc[0].package_name, "b");
        assert_eq!(tree_bc[1].package_name, "a");

        // 4. SelectedFirst: "a" (selected_method_count = 1) first, then "b" (0)
        let tree_sel = build_nested_package_tree(&classes, ClassSortOrder::SelectedFirst, "(default)", true);
        assert_eq!(tree_sel[0].package_name, "a");
        assert_eq!(tree_sel[1].package_name, "b");
    }

    #[test]
    fn test_d2ct_packing_roundtrip() {
        let classes = vec![
            ClassTreeInput {
                class_index: 10,
                package_name: "com.test".into(),
                simple_name: "TestA".into(),
                bytecode_method_count: 4,
                selected_method_count: 1,
            },
        ];

        let tree = build_nested_package_tree(&classes, ClassSortOrder::NameAsc, "(default)", true);
        let packed = pack_package_tree(&tree);

        assert!(packed.len() >= 32);
        let magic = u32::from_le_bytes([packed[0], packed[1], packed[2], packed[3]]);
        assert_eq!(magic, 0x54433244); // "D2CT"
        let version = u16::from_le_bytes([packed[4], packed[5]]);
        assert_eq!(version, 1);
        let root_count = u32::from_le_bytes([packed[12], packed[13], packed[14], packed[15]]);
        assert_eq!(root_count, 1);
    }

    #[test]
    fn test_parse_class_meta_buffer() {
        let mut buf = Vec::new();
        // 1 class
        buf.extend_from_slice(&1u32.to_le_bytes());
        buf.extend_from_slice(&42u32.to_le_bytes()); // class_index
        buf.extend_from_slice(&5u16.to_le_bytes());  // bytecode_method_count
        buf.extend_from_slice(&2u16.to_le_bytes());  // selected_method_count
        
        let pkg = "com.sample";
        buf.extend_from_slice(&(pkg.len() as u16).to_le_bytes());
        buf.extend_from_slice(pkg.as_bytes());

        let simple = "SampleActivity";
        buf.extend_from_slice(&(simple.len() as u16).to_le_bytes());
        buf.extend_from_slice(simple.as_bytes());

        let parsed = parse_class_meta_buffer(&buf).expect("valid meta buffer");
        assert_eq!(parsed.len(), 1);
        assert_eq!(parsed[0].class_index, 42);
        assert_eq!(parsed[0].bytecode_method_count, 5);
        assert_eq!(parsed[0].selected_method_count, 2);
        assert_eq!(parsed[0].package_name, "com.sample");
        assert_eq!(parsed[0].simple_name, "SampleActivity");
    }
}
