package com.diy.relgraph.graph

/** 力导向参数（开发说明 4.4），初始值集中在这里便于整体调参。 */
object ForceConstants {
    const val REPULSION = 2600f
    const val SPRING_LENGTH = 125f
    const val SPRING_STRENGTH = 0.025f
    const val SELECTED_SPRING_LENGTH = 80f
    const val SELECTED_SPRING_STRENGTH = 0.06f
    const val CLUSTER_STRENGTH = 0.012f
    const val CLUSTER_RING_RADIUS = 165f
    const val CHILD_ANCHOR_RADIUS = 70f

    // v1.1 阶段 7 第 8 项：泡泡物理
    const val MEMBER_CENTROID_STRENGTH = 0.03f
    const val CHILD_CENTROID_STRENGTH = 0.04f
    const val PARENT_CENTROID_FOR_CHILD = 0.02f
    const val ANCHOR_STRENGTH = 0.004f
    const val BUBBLE_BASE_RADIUS = 30f
    const val BUBBLE_RADIUS_PER_SQRT_MEMBER = 42f
    const val BUBBLE_CHILD_GAP = 12f
    const val BUBBLE_OVERLAP_RATIO = 0.1f
    const val CROSS_GROUP_SPRING_FACTOR = 0.3f

    const val DAMPING = 0.78f
    const val ALPHA_DECAY = 0.994f
    const val MIN_ALPHA = 0.03f
    const val MAX_VELOCITY = 40f
}

/** 画布尺寸与视觉常量（单位 dp / sp，绘制时按 density 转换）。 */
object GraphMetrics {
    const val NODE_RADIUS = 26f
    const val RING_WIDTH = 3f
    const val SELECTED_RING_GAP = 3f
    const val SELECTED_RING_WIDTH = 2f
    const val LABEL_OFFSET = 8f

    const val LABEL_HIDE_BELOW_SCALE = 0.55f
    const val EDGE_LABEL_MIN_SCALE = 0.85f

    const val EDGE_WIDTH = 1.2f
    const val EDGE_SELECTED_WIDTH = 2f
    const val ARROW_SIZE = 8f
    const val PARALLEL_OFFSET = 12f

    const val WARNING_SIZE = 14f
    const val BADGE_SIZE = 16f

    const val MIN_SCALE = 0.3f
    const val MAX_SCALE = 3f
    const val DIM_ALPHA = 0.15f

    const val CLUSTER_PADDING = 28f
    const val CLUSTER_CHILD_PADDING = 24f
    const val MIN_CLUSTER_RADIUS = 46f
    const val MIN_CHILD_CLUSTER_RADIUS = 36f

    const val NODE_NAME_SIZE = 13f
    const val EDGE_LABEL_SIZE = 11f
    const val CLUSTER_LABEL_SIZE = 12f
}
