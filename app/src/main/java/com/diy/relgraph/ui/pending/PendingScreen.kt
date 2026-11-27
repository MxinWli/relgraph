package com.diy.relgraph.ui.pending

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.diy.relgraph.AppContainer
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.ui.components.RelDivider
import com.diy.relgraph.ui.components.RelEmptyState
import com.diy.relgraph.ui.components.RelScreen
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class PendingViewModel(container: AppContainer, graphId: String) : ViewModel() {
    val data: StateFlow<GraphData> = container.graphDataLoader
        .observe(graphId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GraphData())

    companion object {
        fun factory(container: AppContainer, graphId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { PendingViewModel(container, graphId) }
            }
    }
}

/** 待处理清单：所有含「未分类」值的人物及对应字段。 */
@Composable
fun PendingScreen(
    graphId: String,
    onBack: () -> Unit,
    onOpenPerson: (String) -> Unit,
) {
    val container = localContainer()
    val viewModel: PendingViewModel = viewModel(
        key = graphId,
        factory = PendingViewModel.factory(container, graphId),
    )
    val data by viewModel.data.collectAsStateWithLifecycle()
    val colors = RelTheme.colors
    val pending = data.pendingItems()

    RelScreen(
        title = "待处理",
        onBack = onBack,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val summary = if (pending.isEmpty()) {
                "所有人物都已完成分类。"
            } else {
                "共 ${pending.size} 个人物还有字段是「未分类」。"
            }
            Text(
                text = summary,
                style = RelTheme.typography.bodySmall,
                color = colors.textTertiary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (pending.isEmpty()) {
                RelEmptyState(title = "没有待处理项", hint = "给人物补全字段后，这里会自动清空。")
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(pending, key = { it.personId }) { item ->
                        val person = data.person(item.personId)
                        val fieldNames = item.fieldIds
                            .mapNotNull { fieldId -> data.field(fieldId)?.name }
                            .joinToString("、")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPerson(item.personId) }
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = person?.name ?: "已删除",
                                    style = RelTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "未分类：$fieldNames",
                                    style = RelTheme.typography.bodySmall,
                                    color = colors.warning,
                                )
                            }
                            Text(
                                text = "去处理",
                                style = RelTheme.typography.bodySmall,
                                color = colors.accent,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        RelDivider()
                    }
                }
            }
        }
    }
}
