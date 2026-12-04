package com.dertefter.wearfiles.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.dertefter.wearable.delete.DeleteRoute
import com.dertefter.wearable.file_list.FileListRoute
import com.dertefter.wearable.video.VideoRoute
import com.dertefter.wearable.images.GalleryRoute
import com.dertefter.wearable.home.HomeRoute
import com.dertefter.wearable.music.MusicRoute
import com.dertefter.wearable.music.PlayerRoute
import com.dertefter.wearable.navigation.Routes
import com.dertefter.wearable.new_directory.NewDirectoryRoute
import com.dertefter.wearable.pdf_viewer.PdfViewerRoute
import com.dertefter.wearable.rename.RenameRoute
import com.dertefter.wearable.settings.SettingsRoute
import com.dertefter.wearable.text_viewer.TextViewerRoute
import com.dertefter.wearable.theming.ThemingRoute
import com.google.android.horologist.annotations.ExperimentalHorologistApi
import com.google.android.horologist.compose.nav.SwipeDismissableNavHost
import com.google.android.horologist.compose.nav.composable


@OptIn(ExperimentalHorologistApi::class)
@Composable
fun NavigationGraph(
    navController: NavHostController
) {
    SwipeDismissableNavHost(
        navController = navController, startDestination = Routes.Home
    ) {

        composable<Routes.Home> {
            HomeRoute()
        }

        composable<Routes.Settings> {
            SettingsRoute()
        }

        composable<Routes.Gallery> {
            GalleryRoute()
        }
        composable<Routes.Theming> {
            ThemingRoute()
        }


        composable<Routes.Music> {
            MusicRoute()
        }

        composable<Routes.Player> {
            PlayerRoute()
        }

        composable<Routes.Video> {
            VideoRoute()
        }

        composable<Routes.FilesList> { backStackEntry ->

            val args = backStackEntry.toRoute<Routes.FilesList>()

            FileListRoute(
                path = args.path
            )
        }


        composable<Routes.TextViewer> { backStackEntry ->

            val args = backStackEntry.toRoute<Routes.TextViewer>()

            TextViewerRoute(
                uriString = args.uriString
            )
        }

        composable<Routes.PdfViewer> { backStackEntry ->

            val args = backStackEntry.toRoute<Routes.PdfViewer>()

            PdfViewerRoute(
                uriString = args.uriString
            )
        }


        composable<Routes.Rename> { backStackEntry ->

            val args = backStackEntry.toRoute<Routes.Rename>()

            RenameRoute(
                path = args.path
            )
        }

        composable<Routes.NewDirectory> { backStackEntry ->

            val args = backStackEntry.toRoute<Routes.NewDirectory>()

            NewDirectoryRoute(
                path = args.path
            )
        }

        composable<Routes.Delete> { backStackEntry ->
            val args = backStackEntry.toRoute<Routes.Delete>()
            DeleteRoute(
                paths = args.paths
            )
        }

    }
}
