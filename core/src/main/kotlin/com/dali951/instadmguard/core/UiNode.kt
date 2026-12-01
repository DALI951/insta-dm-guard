package com.dali951.instadmguard.core

data class NodeBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

data class UiNode(
    val index: Int,
    val parentIndex: Int?,
    val packageName: String = "com.instagram.android",
    val viewId: String = "",
    val text: String = "",
    val contentDesc: String = "",
    val hintText: String = "",
    val className: String = "",
    val isClickable: Boolean = false,
    val isSelected: Boolean = false,
    val isFocused: Boolean = false,
    val isEditable: Boolean = false,
    val bounds: NodeBounds = NodeBounds(0, 0, 0, 0)
)

enum class InstagramScreenState {
    DM_INBOX,
    DM_THREAD,
    DM_AUXILIARY,
    HOME_FEED,
    REELS,
    SINGLE_POST,
    OUTSIDE_DM,
    TRANSIENT
}

data class ScreenClassification(
    val state: InstagramScreenState,
    val dmButtonNodeIndex: Int? = null,
    val homeTabNodeIndex: Int? = null,
    val itemSignature: String? = null,
    val storiesTrayBottomPx: Int? = null,
    val bottomBarTopPx: Int? = null
)
