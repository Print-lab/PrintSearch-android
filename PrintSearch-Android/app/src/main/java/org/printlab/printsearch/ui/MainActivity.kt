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

private enum class Screen { SEARCH, SETTINGS, LIBRARY }

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PrintSearchTheme {
                val vm: MainViewModel = viewModel()
                var screen by rememberSaveable { mutableStateOf(Screen.SEARCH) }
                BackHandler(enabled = screen != Screen.SEARCH) { screen = Screen.SEARCH }
                BackHandler(enabled = screen == Screen.SEARCH && vm.hasSearched) { vm.goHome() }
                when (screen) {
                    Screen.SETTINGS -> SettingsScreen(vm) { screen = Screen.SEARCH }
                    Screen.LIBRARY -> LibraryScreen(vm) { screen = Screen.SEARCH }
                    Screen.SEARCH -> SearchScreen(vm, onSettings = { screen = Screen.SETTINGS }, onLibrary = { screen = Screen.LIBRARY })
                }
            }
        }
    }
}
