package org.printlab.printsearch.ui

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import org.printlab.printsearch.data.Prefs

private enum class Screen { GUIDE, SEARCH, SETTINGS, LIBRARY }

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The theme chosen in the settings (system / light / dark) must be set before the window is created.
        AppCompatDelegate.setDefaultNightMode(nightModeFor(Prefs(this).theme))
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            PrintSearchTheme(accent = vm.accent) {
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
