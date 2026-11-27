package com.diy.relgraph.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.diy.relgraph.AppContainer
import com.diy.relgraph.RelGraphApp

/** 取得全局依赖容器。 */
@Composable
fun localContainer(): AppContainer {
    val context = LocalContext.current
    return remember(context) { (context.applicationContext as RelGraphApp).container }
}
