package io.legado.app.ui.main

/**
 * 重页面独立 Activity 宿主：只复用 MainActivity 的 Compose 壳和 Nav3 路由，
 * 页面打开/关闭交给系统 Activity 窗口动画处理（复刻阅读 X）。
 */
class BookInfoActivity : MainActivity() {
    override val isDestinationActivity: Boolean get() = true
}

class ReadBookActivity : MainActivity() {
    override val isDestinationActivity: Boolean get() = true
}

class ReadMangaActivity : MainActivity() {
    override val isDestinationActivity: Boolean get() = true
}

class AudioPlayActivity : MainActivity() {
    override val isDestinationActivity: Boolean get() = true
}

class VideoPlayerActivity : MainActivity() {
    override val isDestinationActivity: Boolean get() = true
}
