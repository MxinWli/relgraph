package com.diy.relgraph.util

import kotlin.math.max

/** 图片采样计算，单独抽出来便于 JVM 单元测试。 */
object ImageSampling {

    /**
     * 返回 2 的幂次 inSampleSize，使解码后的长边尽量不小于 maxEdge，
     * 同时避免一次性把 12MP 原图全部读进内存。
     */
    fun sampleSize(width: Int, height: Int, maxEdge: Int): Int {
        if (width <= 0 || height <= 0 || maxEdge <= 0) return 1
        var sample = 1
        while (max(width, height) / (sample * 2) >= maxEdge) {
            sample *= 2
        }
        return sample
    }
}
