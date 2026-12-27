package org.printlab.printsearch.ui

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel

private enum class Screen { GUIDE, SEARCH, SETTINGS, LIBRARY }

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PrintSearchTheme {
                val vm: MainViewModel = viewModel()
                var screen by rememberSaveable { mutableStateOf(if (vm.guideDone) Screen.SEARCH else Screen.GUIDE) }
                BackHandler(enabled = screen != Screen.SEARCH) { screen = Screen.SEARCH }
                BackHandler(enabled = screen == Screen.SEARCH && vm.hasSearched) { vm.goHome() }
                BackHandler(enabled = screen == Screen.GUIDE) { vm.finishGuide(); screen = Screen.SEARCH }
                when (screen) {
                    Screen.GUIDE -> GuideScreen { vm.finishGuide(); screen = Screen.SEARCH }
                    Screen.SETTINGS -> SettingsScreen(vm, onBack = { screen = Screen.SEARCH }, onGuide = { screen = Screen.GUIDE })
                    Screen.LIBRARY -> LibraryScreen(vm) { screen = Screen.SEARCH }
                    Screen.SEARCH -> SearchScreen(vm, onSettings = { screen = Screen.SETTINGS }, onLibrary = { screen = Screen.LIBRARY })
                }
            }
        }
    }
}
