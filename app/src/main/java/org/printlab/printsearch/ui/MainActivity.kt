package org.printlab.printsearch.ui

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PrintSearchTheme {
                val vm: MainViewModel = viewModel()
                var inSettings by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = inSettings) { inSettings = false }
                BackHandler(enabled = !inSettings && vm.hasSearched) { vm.goHome() }
                if (inSettings) SettingsScreen(vm) { inSettings = false }
                else SearchScreen(vm) { inSettings = true }
            }
        }
    }
}
