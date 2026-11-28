package com.diy.relgraph.ui.nav

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.diy.relgraph.ui.field.FieldDetailScreen
import com.diy.relgraph.ui.field.FieldManageScreen
import com.diy.relgraph.ui.graph.GraphScreen
import com.diy.relgraph.ui.list.GraphListScreen
import com.diy.relgraph.ui.pending.PendingScreen
import com.diy.relgraph.ui.person.PersonDetailScreen
import com.diy.relgraph.ui.relation.RelationEditScreen
import com.diy.relgraph.ui.theme.RelTheme
import com.diy.relgraph.ui.timeline.TimelineScreen

object Routes {
    const val LIST = "graphs"
    const val GRAPH = "graph/{graphId}"
    const val PERSON = "graph/{graphId}/person/{personId}"
    const val RELATION = "graph/{graphId}/relation/{relationId}?from={from}&to={to}"
    const val FIELDS = "graph/{graphId}/fields"
    const val FIELD = "graph/{graphId}/field/{fieldId}"
    const val TIMELINE = "graph/{graphId}/timeline"
    const val PENDING = "graph/{graphId}/pending"

    fun graph(id: String) = "graph/$id"
    fun personNew(graphId: String) = "graph/$graphId/person/new"
    fun personEdit(graphId: String, personId: String) = "graph/$graphId/person/$personId"
    fun relationNew(graphId: String, fromId: String, toId: String) =
        "graph/$graphId/relation/new?from=$fromId&to=$toId"
    fun relationEdit(graphId: String, relationId: String) =
        "graph/$graphId/relation/$relationId?from=&to="
    fun fields(graphId: String) = "graph/$graphId/fields"
    fun field(graphId: String, fieldId: String) = "graph/$graphId/field/$fieldId"
    fun timeline(graphId: String) = "graph/$graphId/timeline"
    fun pending(graphId: String) = "graph/$graphId/pending"
}

@Composable
fun AppNav() {
    val navController = rememberNavController()
    val colors = RelTheme.colors

    Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Routes.LIST,
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
        ) {
            composable(Routes.LIST) {
                GraphListScreen(onOpenGraph = { graphId ->
                    navController.navigate(Routes.graph(graphId))
                })
            }

            composable(
                route = Routes.GRAPH,
                arguments = listOf(navArgument("graphId") { type = NavType.StringType }),
            ) { entry ->
                val graphId = entry.arguments?.getString("graphId").orEmpty()
                GraphScreen(
                    graphId = graphId,
                    onBack = { navController.popBackStack() },
                    onEditPerson = { personId ->
                        navController.navigate(Routes.personEdit(graphId, personId))
                    },
                    onNewRelation = { fromId, toId ->
                        navController.navigate(Routes.relationNew(graphId, fromId, toId))
                    },
                    onFields = { navController.navigate(Routes.fields(graphId)) },
                    onPending = { navController.navigate(Routes.pending(graphId)) },
                    onTimeline = { navController.navigate(Routes.timeline(graphId)) },
                )
            }

            composable(
                route = Routes.PERSON,
                arguments = listOf(
                    navArgument("graphId") { type = NavType.StringType },
                    navArgument("personId") { type = NavType.StringType },
                ),
            ) { entry ->
                val graphId = entry.arguments?.getString("graphId").orEmpty()
                val personId = entry.arguments?.getString("personId").orEmpty()
                PersonDetailScreen(
                    graphId = graphId,
                    personId = personId,
                    onBack = { navController.popBackStack() },
                    onEditRelation = { relationId ->
                        navController.navigate(Routes.relationEdit(graphId, relationId))
                    },
                    onNewRelation = { toId ->
                        navController.navigate(Routes.relationNew(graphId, personId, toId))
                    },
                )
            }

            composable(
                route = Routes.RELATION,
                arguments = listOf(
                    navArgument("graphId") { type = NavType.StringType },
                    navArgument("relationId") { type = NavType.StringType },
                    navArgument("from") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument("to") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) { entry ->
                val graphId = entry.arguments?.getString("graphId").orEmpty()
                val relationId = entry.arguments?.getString("relationId").orEmpty()
                val fromId = entry.arguments?.getString("from").orEmpty()
                val toId = entry.arguments?.getString("to").orEmpty()
                RelationEditScreen(
                    graphId = graphId,
                    relationId = relationId,
                    fromId = fromId,
                    toId = toId,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = Routes.FIELDS,
                arguments = listOf(navArgument("graphId") { type = NavType.StringType }),
            ) { entry ->
                val graphId = entry.arguments?.getString("graphId").orEmpty()
                FieldManageScreen(
                    graphId = graphId,
                    onBack = { navController.popBackStack() },
                    onOpenField = { fieldId ->
                        navController.navigate(Routes.field(graphId, fieldId))
                    },
                )
            }

            composable(
                route = Routes.FIELD,
                arguments = listOf(
                    navArgument("graphId") { type = NavType.StringType },
                    navArgument("fieldId") { type = NavType.StringType },
                ),
            ) { entry ->
                FieldDetailScreen(
                    graphId = entry.arguments?.getString("graphId").orEmpty(),
                    fieldId = entry.arguments?.getString("fieldId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = Routes.TIMELINE,
                arguments = listOf(navArgument("graphId") { type = NavType.StringType }),
            ) { entry ->
                TimelineScreen(
                    graphId = entry.arguments?.getString("graphId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }

            composable(
                route = Routes.PENDING,
                arguments = listOf(navArgument("graphId") { type = NavType.StringType }),
            ) { entry ->
                val graphId = entry.arguments?.getString("graphId").orEmpty()
                PendingScreen(
                    graphId = graphId,
                    onBack = { navController.popBackStack() },
                    onOpenPerson = { personId ->
                        navController.navigate(Routes.personEdit(graphId, personId))
                    },
                )
            }
        }
    }
}
