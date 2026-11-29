package com.dex2c.studio.dex

import com.dex2c.studio.ui.ClassSortOrder
import com.dex2c.studio.ui.screens.buildNestedPackageTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class D2ctPackageTreeTest {

  private fun createMethod(
    classDesc: String,
    methodName: String,
    methodIndex: Int,
    hasBytecode: Boolean = true,
  ): DexEncodedMethod {
    val methodRef = DexMethodRef(
      definingClass = classDesc,
      proto = DexProto(shorty = "V", returnType = "V", parameterTypes = emptyList()),
      name = methodName,
    )
    return DexEncodedMethod(
      id = "$classDesc->$methodName()V",
      methodIndex = methodIndex,
      methodRef = methodRef,
      accessFlags = 1,
      isDirect = true,
      codeMeta = if (hasBytecode) DexCodeMeta(1, 1, 0, 0, 2, 0) else null,
      sourceEntryName = "classes.dex",
    )
  }

  private fun createSampleClasses(): List<DexClassInfo> {
    return listOf(
      DexClassInfo(
        classIndex = 0,
        descriptor = "Lcom/example/ui/main/MainActivity;",
        fullName = "com.example.ui.main.MainActivity",
        packageName = "com.example.ui.main",
        simpleName = "MainActivity",
        superclass = "Ljava/lang/Object;",
        interfaces = emptyList(),
        sourceFile = "MainActivity.java",
        accessFlags = 1,
        directMethods = listOf(
          createMethod("Lcom/example/ui/main/MainActivity;", "onCreate", 0),
          createMethod("Lcom/example/ui/main/MainActivity;", "onResume", 1),
        ),
        virtualMethods = emptyList(),
        instanceFields = emptyList(),
        staticFields = emptyList(),
      ),
      DexClassInfo(
        classIndex = 1,
        descriptor = "Lcom/example/ui/main/MainViewModel;",
        fullName = "com.example.ui.main.MainViewModel",
        packageName = "com.example.ui.main",
        simpleName = "MainViewModel",
        superclass = "Ljava/lang/Object;",
        interfaces = emptyList(),
        sourceFile = "MainViewModel.java",
        accessFlags = 1,
        directMethods = listOf(
          createMethod("Lcom/example/ui/main/MainViewModel;", "loadData", 2),
        ),
        virtualMethods = emptyList(),
        instanceFields = emptyList(),
        staticFields = emptyList(),
      ),
      DexClassInfo(
        classIndex = 2,
        descriptor = "Lcom/example/util/StringUtils;",
        fullName = "com.example.util.StringUtils",
        packageName = "com.example.util",
        simpleName = "StringUtils",
        superclass = "Ljava/lang/Object;",
        interfaces = emptyList(),
        sourceFile = "StringUtils.java",
        accessFlags = 1,
        directMethods = emptyList(),
        virtualMethods = emptyList(),
        instanceFields = emptyList(),
        staticFields = emptyList(),
      ),
      DexClassInfo(
        classIndex = 3,
        descriptor = "LRootClass;",
        fullName = "RootClass",
        packageName = "(default)",
        simpleName = "RootClass",
        superclass = "Ljava/lang/Object;",
        interfaces = emptyList(),
        sourceFile = "RootClass.java",
        accessFlags = 1,
        directMethods = listOf(
          createMethod("LRootClass;", "run", 3),
        ),
        virtualMethods = emptyList(),
        instanceFields = emptyList(),
        staticFields = emptyList(),
      ),
    )
  }

  @Test
  fun testPackClassMetadata() {
    val classes = createSampleClasses()
    val selectedIds = setOf("Lcom/example/ui/main/MainActivity;->onCreate()V")
    val packed = D2ctBinaryDecoder.packClassMetadata(classes, selectedIds)

    assertTrue(packed.size > 20)
    val buf = ByteBuffer.wrap(packed).order(ByteOrder.LITTLE_ENDIAN)
    val count = buf.getInt()
    assertEquals(classes.size, count)

    val c0Idx = buf.getInt()
    val c0Bytecode = buf.getShort().toInt()
    val c0Selected = buf.getShort().toInt()
    assertEquals(0, c0Idx)
    assertEquals(2, c0Bytecode)
    assertEquals(1, c0Selected)
  }

  @Test
  fun testD2ctDecoderSyntheticBuffer() {
    val classes = createSampleClasses()

    val str1 = "com.example".toByteArray(Charsets.UTF_8)
    val str2 = "example".toByteArray(Charsets.UTF_8)
    val strTableSize = (2 + str1.size) + (2 + str2.size)

    val stringOffset = 32
    val nodesOffset = 32 + strTableSize

    val buf = ByteBuffer.allocate(nodesOffset + 64).order(ByteOrder.LITTLE_ENDIAN)
    buf.putInt(0x54433244) // D2CT
    buf.putShort(1.toShort())
    buf.putShort(0.toShort())
    buf.putInt(32)
    buf.putInt(1) // root count
    buf.putInt(1) // total nodes
    buf.putInt(2) // string count
    buf.putInt(stringOffset)
    buf.putInt(nodesOffset)

    // String table
    buf.putShort(str1.size.toShort())
    buf.put(str1)
    buf.putShort(str2.size.toShort())
    buf.put(str2)

    // Node 0
    buf.putInt(0) // pkg_idx
    buf.putInt(1) // lbl_idx
    buf.putShort(0.toShort()) // depth
    buf.putShort(0.toShort()) // child_count
    buf.putInt(3) // total_bytecode
    buf.putInt(1) // selected_count
    buf.putInt(2) // direct_class_count
    buf.putInt(0) // class idx 0
    buf.putInt(1) // class idx 1
    buf.putInt(2) // subtree_class_count
    buf.putInt(0) // class idx 0
    buf.putInt(1) // class idx 1

    val bytes = ByteArray(buf.position())
    buf.position(0)
    buf.get(bytes)

    val decoded = D2ctBinaryDecoder.decodeTree(bytes, classes)
    assertEquals(1, decoded.size)

    val group = decoded[0]
    assertEquals("com.example", group.packageName)
    assertEquals("example", group.displayLabel)
    assertEquals(0, group.depth)
    assertEquals(3, group.totalBytecodeMethods)
    assertEquals(1, group.selectedMethodCount)
    assertEquals(2, group.directClasses.size)
    assertEquals("MainActivity", group.directClasses[0].simpleName)
    assertEquals("MainViewModel", group.directClasses[1].simpleName)
  }

  @Test
  fun testBuildNestedPackageTreeParityAndCompaction() {
    val classes = createSampleClasses()
    val selectedIds = setOf("Lcom/example/ui/main/MainActivity;->onCreate()V")

    val tree = buildNestedPackageTree(
      classes = classes,
      selectedMethodIds = selectedIds,
      sortOrder = ClassSortOrder.NAME_ASC,
      defaultPackageLabel = "(default)",
      compactMiddlePackages = true,
    )

    assertEquals(2, tree.size) // (default) and com

    val defaultGroup = tree.find { it.packageName == "(default)" }
    assertNotNull(defaultGroup)
    assertEquals(1, defaultGroup!!.directClasses.size)
    assertEquals("RootClass", defaultGroup.directClasses[0].simpleName)

    val comGroup = tree.find { it.packageName == "com" }
    assertNotNull(comGroup)
    assertEquals(0, comGroup!!.depth)
    assertEquals(1, comGroup.children.size) // example

    val exampleGroup = comGroup.children[0]
    assertEquals("com.example", exampleGroup.packageName)
    assertEquals(1, exampleGroup.depth)
    assertEquals(2, exampleGroup.children.size) // ui.main and util

    // Verify Dex Editor Plus style middle package compaction:
    // ui.main compacted at depth 2
    val uiMainGroup = exampleGroup.children.find { it.displayLabel == "ui.main" }
    assertNotNull(uiMainGroup)
    assertEquals("com.example.ui.main", uiMainGroup!!.packageName)
    assertEquals(2, uiMainGroup.depth)
    assertEquals(2, uiMainGroup.directClasses.size)
    assertEquals(1, uiMainGroup.selectedMethodCount)
    assertEquals(3, uiMainGroup.totalBytecodeMethods) // 2 from MainActivity + 1 from MainViewModel
  }
}
