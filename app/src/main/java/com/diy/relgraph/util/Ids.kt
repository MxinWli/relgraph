package com.diy.relgraph.util

import java.util.UUID

/** 统一的 id 生成：所有实体主键都是 UUID 字符串。 */
fun newId(): String = UUID.randomUUID().toString()

/** 列表内移动元素，用于拖动排序。 */
fun <T> List<T>.moveItem(from: Int, to: Int): List<T> {
    if (from == to) return this
    if (from !in indices || to !in indices) return this
    val list = toMutableList()
    val item = list.removeAt(from)
    list.add(to, item)
    return list
}
