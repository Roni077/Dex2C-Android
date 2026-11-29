package com.dex2c.studio.dex

import com.dex2c.studio.ui.screens.PackageGroup
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * High-performance binary decoder for the packed native package tree buffer ('D2CT').
 * Operates on direct off-heap or heap byte buffers from JNI with zero unnecessary
 * intermediate collections or duplicate string allocations.
 */
object D2ctBinaryDecoder {

  private const val D2CT_MAGIC = 0x54433244 // 'D', '2', 'C', 'T' in Little-Endian
  private const val SUPPORTED_VERSION = 1

  /**
   * Decodes a D2CT binary buffer into a list of [PackageGroup] trees,
   * referencing original [DexClassInfo] objects from [classes].
   */
  fun decodeTree(
    bytes: ByteArray,
    classes: List<DexClassInfo>,
  ): List<PackageGroup> {
    if (bytes.size < 32) return emptyList()
    val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    return decodeTree(buf, classes)
  }

  /**
   * Decodes a D2CT [ByteBuffer] into a list of [PackageGroup] trees,
   * referencing original [DexClassInfo] objects from [classes].
   */
  fun decodeTree(
    buffer: ByteBuffer,
    classes: List<DexClassInfo>,
  ): List<PackageGroup> {
    val buf = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
    buf.position(0)

    if (buf.remaining() < 32) return emptyList()

    val magic = buf.getInt()
    if (magic != D2CT_MAGIC) {
      throw IllegalArgumentException("Invalid D2CT magic: 0x${Integer.toHexString(magic)}")
    }

    val version = buf.getShort().toInt() and 0xFFFF
    if (version != SUPPORTED_VERSION) {
      throw IllegalArgumentException("Unsupported D2CT version: $version (expected $SUPPORTED_VERSION)")
    }

    val flags = buf.getShort().toInt() and 0xFFFF
    val headerSize = buf.getInt()
    val rootGroupsCount = buf.getInt()
    val totalNodesCount = buf.getInt()
    val stringPoolCount = buf.getInt()
    val stringPoolOffset = buf.getInt()
    val nodesOffset = buf.getInt()

    if (rootGroupsCount <= 0 || totalNodesCount <= 0) {
      return emptyList()
    }

    // 1. Unpack String Pool
    buf.position(stringPoolOffset)
    val stringPool = unpackStringPool(buf, stringPoolCount)

    // 2. Unpack Node Hierarchy
    buf.position(nodesOffset)
    val rootGroups = ArrayList<PackageGroup>(rootGroupsCount)
    for (i in 0 until rootGroupsCount) {
      rootGroups.add(readNode(buf, stringPool, classes))
    }

    return rootGroups
  }

  private fun readNode(
    buf: ByteBuffer,
    stringPool: Array<String>,
    classes: List<DexClassInfo>,
  ): PackageGroup {
    val pkgIdx = buf.getInt()
    val lblIdx = buf.getInt()
    val depth = buf.getShort().toInt() and 0xFFFF
    val childCount = buf.getShort().toInt() and 0xFFFF
    val totalBytecode = buf.getInt()
    val selectedCount = buf.getInt()

    val packageName = stringPool.getOrElse(pkgIdx) { "" }
    val displayLabel = stringPool.getOrElse(lblIdx) { "" }

    // Direct classes
    val directCount = buf.getInt()
    val directClasses = ArrayList<DexClassInfo>(directCount)
    for (i in 0 until directCount) {
      val cIdx = buf.getInt()
      if (cIdx in classes.indices) {
        directClasses.add(classes[cIdx])
      }
    }

    // Subtree classes
    val subtreeCount = buf.getInt()
    val subtreeClasses = ArrayList<DexClassInfo>(subtreeCount)
    for (i in 0 until subtreeCount) {
      val cIdx = buf.getInt()
      if (cIdx in classes.indices) {
        subtreeClasses.add(classes[cIdx])
      }
    }

    // Children (pre-order recursive)
    val children = ArrayList<PackageGroup>(childCount)
    for (i in 0 until childCount) {
      children.add(readNode(buf, stringPool, classes))
    }

    return PackageGroup(
      packageName = packageName,
      displayLabel = displayLabel,
      depth = depth,
      directClasses = directClasses,
      subtreeClasses = subtreeClasses,
      subpackageCount = childCount,
      totalBytecodeMethods = totalBytecode,
      selectedMethodCount = selectedCount,
      children = children,
    )
  }

  private fun unpackStringPool(buf: ByteBuffer, count: Int): Array<String> {
    val pool = Array(count) { "" }
    val tempBytes = ByteArray(1024)

    for (i in 0 until count) {
      val len = buf.getShort().toInt() and 0xFFFF
      if (len == 0) {
        pool[i] = ""
        continue
      }
      val target = if (len <= tempBytes.size) tempBytes else ByteArray(len)
      buf.get(target, 0, len)
      pool[i] = String(target, 0, len, Charsets.UTF_8)
    }
    return pool
  }

  /**
   * Packs class metadata into a flat binary buffer for transfer to native Rust engine
   * when raw DEX bytes or DEX handle are not available.
   */
  fun packClassMetadata(
    classes: List<DexClassInfo>,
    selectedMethodIds: Set<String>,
  ): ByteArray {
    var estimatedSize = 4 + classes.size * 32
    for (cls in classes) {
      estimatedSize += cls.packageName.length * 2 + cls.simpleName.length * 2
    }

    val buf = ByteBuffer.allocate(estimatedSize).order(ByteOrder.LITTLE_ENDIAN)
    buf.putInt(classes.size)

    for ((idx, cls) in classes.withIndex()) {
      buf.putInt(idx) // input index
      buf.putShort(cls.bytecodeMethodCount.toShort())

      var selected = 0
      if (selectedMethodIds.isNotEmpty()) {
        for (m in cls.allMethods) {
          if (m.id in selectedMethodIds) selected++
        }
      }
      buf.putShort(selected.toShort())

      val pkgBytes = cls.packageName.toByteArray(Charsets.UTF_8)
      buf.putShort(pkgBytes.size.toShort())
      buf.put(pkgBytes)

      val simpleBytes = cls.simpleName.toByteArray(Charsets.UTF_8)
      buf.putShort(simpleBytes.size.toShort())
      buf.put(simpleBytes)
    }

    val result = ByteArray(buf.position())
    buf.position(0)
    buf.get(result)
    return result
  }
}
