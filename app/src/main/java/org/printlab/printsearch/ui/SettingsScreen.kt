@file:OptIn(ExperimentalMaterial3Api::class)

package org.printlab.printsearch.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.printlab.printsearch.R
import org.printlab.printsearch.data.Accent
import org.printlab.printsearch.data.SearchMode
import org.printlab.printsearch.data.Site

/** Same structure as the desktop Settings page: General, then the site connections. */
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onGuide: () -> Unit) {
    val c = PS.colors
    val ctx = LocalContext.current
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    LaunchedEffect(Unit) { vm.resetExport() }
    var exportDialog by remember { mutableStateOf(false) }
    var includeLibrary by rememberSaveable { mutableStateOf(false) }
    val settingsFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) vm.exportSettings(u, includeLibrary, currentLanguage())
    }
    var importTokens by rememberSaveable { mutableStateOf(true) }
    var importLibrary by rememberSaveable { mutableStateOf(true) }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) vm.prepareImport(u, importTokens, importLibrary)
    }
    LaunchedEffect(vm.mode, vm.serverUrl) {
        if (vm.mode == SearchMode.SERVER && vm.serverUrl.isNotEmpty()) vm.refreshServerStatus()
    }
    Scaffold(containerColor = c.bg) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                OutlineButton(stringResource(R.string.ps_back), Modifier.heightIn(min = 44.dp), onClick = onBack)
            }
            item { Text(stringResource(R.string.ps_settings), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = c.text) }

            // General
            item {
                PSCard {
                    Text(stringResource(R.string.ps_general), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                    LanguageSelect()
                    Select(
                        stringResource(R.string.theme_label),
                        listOf(
                            "system" to stringResource(R.string.theme_system),
                            "light" to stringResource(R.string.theme_light),
                            "dark" to stringResource(R.string.theme_dark),
                        ),
                        vm.theme,
                    ) { vm.changeTheme(it) }
                    AccentPicker(vm)
                    PSSwitchRow(stringResource(R.string.ps_historyLabel), vm.historyEnabled) { vm.changeHistoryEnabled(it) }
                    if (vm.history.isNotEmpty()) {
                        OutlineButton(stringResource(R.string.ps_clearHistory)) { vm.clearHistory() }
                    }
                }
            }

            // Import settings (PrintSearch 0.5.0)
            item {
                PSCard {
                    Text(stringResource(R.string.import_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                    Text(stringResource(R.string.import_hint), fontSize = 13.sp, color = c.muted)
                    PSSwitchRow(stringResource(R.string.import_tokens), importTokens) { importTokens = it }
                    PSSwitchRow(stringResource(R.string.import_library), importLibrary) { importLibrary = it }
                    OutlineButton(stringResource(R.string.import_btn), Modifier.heightIn(min = 44.dp)) {
                        importFile.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                    vm.importMessage?.let {
                        Text(
                            it.text, fontSize = 13.sp,
                            color = when (it.tone) {
                                MainViewModel.Tone.OK -> c.ok
                                MainViewModel.Tone.INFO -> c.muted
                                MainViewModel.Tone.ERROR -> c.bad
                            },
                        )
                    }
                }
            }

            // Search mode (Android specific)
            item { ModeCard(vm) }

            if (vm.mode == SearchMode.SERVER) {
                item { ServerCard(vm) }
                item { ServerSitesCard(vm) }
            } else {
                item { Text(stringResource(R.string.ps_connections), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.text) }
                if (!vm.secureStorage) {
                    item { Msg(error = true) { Text(stringResource(R.string.keys_insecure), fontSize = 13.sp, color = c.bad) } }
                }
                item { Text(stringResource(R.string.keys_note), fontSize = 13.sp, color = c.muted) }
                keyCard(vm, Site.THINGIVERSE, R.string.hint_thingiverse, R.string.ps_tokenApp, twoFields = false)
                keyCard(vm, Site.CULTS, R.string.ps_hint_cults3d, R.string.ps_apiKey, twoFields = true)
                keyCard(vm, Site.MYMINIFACTORY, R.string.ps_hint_myminifactory, R.string.ps_apiKey, twoFields = false)
                item {
                    PSCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SiteIcon(Site.PRINTABLES, 22.dp); SiteIcon(Site.MAKERWORLD, 22.dp); SiteIcon(Site.THANGS, 22.dp)
                        }
                        Text(stringResource(R.string.no_account_sites), fontSize = 13.sp, color = c.muted)
                    }
                }
            }

            // Laser mode (PrintSearch 0.5.0)
            item {
                PSCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Site.LASER.forEach { SiteIcon(it, 22.dp) }
                        Text(stringResource(R.string.laser_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                    }
                    Text(stringResource(R.string.laser_hint), fontSize = 13.sp, color = c.muted)
                }
            }

            // Advanced
            item {
                PSCard {
                    Text(stringResource(R.string.advanced), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                    OutlineButton(stringResource(R.string.show_guide), Modifier.heightIn(min = 44.dp), onClick = onGuide)
                    OutlineButton(stringResource(R.string.export_settings), Modifier.heightIn(min = 44.dp)) { exportDialog = true }
                    vm.settingsExport?.let {
                        if (it.isEmpty()) Text(stringResource(R.string.settings_exported), fontSize = 13.sp, color = c.ok)
                        else Text(stringResource(R.string.export_failed, it), fontSize = 13.sp, color = c.bad)
                    }
                    OutlineButton(stringResource(R.string.clear_cache)) { vm.clearCache() }
                    if (vm.cacheCleared) Text(stringResource(R.string.cache_cleared), fontSize = 13.sp, color = c.muted)
                    Text(stringResource(R.string.version, version), fontSize = 13.sp, color = c.muted)
                }
            }
            item { Text(stringResource(R.string.legal), fontSize = 12.sp, color = c.muted) }
        }
    }

    vm.importPreview?.let { p ->
        AlertDialog(
            onDismissRequest = { vm.cancelImport() },
            containerColor = c.card, titleContentColor = c.text, textContentColor = c.text,
            title = { Text(stringResource(R.string.import_confirm_title, p.fileName)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (p.connections.isNotEmpty()) {
                        Text("• " + stringResource(R.string.import_line_tokens, p.connections.joinToString(", ") { it.label }), fontSize = 14.sp)
                    }
                    p.report?.let { r ->
                        Text("• " + stringResource(R.string.import_line_lib, r.models, r.favorites, r.collectionsCreated, r.collectionItems), fontSize = 14.sp)
                        if (r.skipped > 0) Text(stringResource(R.string.import_skipped, r.skipped), fontSize = 13.sp, color = c.muted)
                    }
                    if (p.interfaceChanges) Text("• " + stringResource(R.string.import_line_ui), fontSize = 14.sp)
                    p.notes.forEach { Text(it, fontSize = 13.sp, color = c.muted) }
                }
            },
            confirmButton = { TextButton(onClick = { vm.confirmImport() }) { Text(stringResource(R.string.import_action), color = c.accent) } },
            dismissButton = { TextButton(onClick = { vm.cancelImport() }) { Text(stringResource(R.string.cancel), color = c.muted) } },
        )
    }

    if (exportDialog) {
        AlertDialog(
            onDismissRequest = { exportDialog = false },
            containerColor = c.card, titleContentColor = c.text, textContentColor = c.text,
            title = { Text(stringResource(R.string.export_settings)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.export_settings_note), fontSize = 14.sp, color = c.muted)
                    PSSwitchRow(stringResource(R.string.include_library), includeLibrary) { includeLibrary = it }
                }
            },
            confirmButton = {
                TextButton(onClick = { exportDialog = false; settingsFile.launch("printsearch-settings.json") }) {
                    Text(stringResource(R.string.export_action), color = c.accent)
                }
            },
            dismissButton = { TextButton(onClick = { exportDialog = false }) { Text(stringResource(R.string.cancel), color = c.muted) } },
        )
    }
}

private fun currentLanguage(): String = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')

/** App language on every Android version: English, French, German or the system language. */
@Composable
private fun LanguageSelect() {
    val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
    Select(
        stringResource(R.string.ps_language),
        listOf(
            "" to stringResource(R.string.language_system_default),
            "en" to "English", "fr" to "Français", "de" to "Deutsch",
        ),
        if (current in listOf("en", "fr", "de")) current else "",
    ) { code ->
        AppCompatDelegate.setApplicationLocales(
            if (code.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(code)
        )
    }
}

/** Main colour (PrintSearch 0.6.0): the six colours of the desktop app, or any "#rrggbb". */
@Composable
private fun AccentPicker(vm: MainViewModel) {
    val c = PS.colors
    var custom by remember(vm.accent) { mutableStateOf(vm.accent) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.accent_label), color = c.muted, fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            Accent.PRESETS.forEach { v ->
                val selected = vm.accent == v
                val rgb = if (v.isEmpty()) 0x2F6FED else v.substring(1).toInt(16)
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { vm.changeAccent(v) }, contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(Color(0xFF000000.toInt() or rgb))
                            .border(if (selected) 3.dp else 1.dp, if (selected) c.text else c.line, CircleShape),
                    )
                }
            }
        }
        OutlinedTextField(
            value = custom,
            onValueChange = {
                custom = it.take(7).lowercase()
                if (Accent.isHex(custom)) vm.changeAccent(custom)
            },
            modifier = Modifier.width(220.dp), singleLine = true, shape = RoundedCornerShape(12.dp),
            label = { Text(stringResource(R.string.accent_custom)) }, placeholder = { Text("#2f6fed") },
            isError = custom.isNotEmpty() && !Accent.isHex(custom), colors = psFieldColors(),
        )
    }
}

@Composable
private fun ModeCard(vm: MainViewModel) {
    val c = PS.colors
    PSCard {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.mode_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text)
            ModeOption(vm, SearchMode.STANDALONE, R.string.mode_standalone, R.string.mode_standalone_desc)
            ModeOption(vm, SearchMode.SERVER, R.string.mode_server, R.string.mode_server_desc)
        }
    }
}

@Composable
private fun ModeOption(vm: MainViewModel, mode: SearchMode, title: Int, desc: Int) {
    val c = PS.colors
    Row(
        Modifier.fillMaxWidth().selectable(selected = vm.mode == mode, role = Role.RadioButton, onClick = { vm.changeMode(mode) }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(
            selected = vm.mode == mode, onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = c.accent, unselectedColor = c.muted),
        )
        Column {
            Text(stringResource(title), color = c.text)
            Text(stringResource(desc), fontSize = 13.sp, color = c.muted)
        }
    }
}

@Composable
private fun ServerCard(vm: MainViewModel) {
    val c = PS.colors
    var text by remember { mutableStateOf(vm.serverUrl) }
    var invalid by remember { mutableStateOf(false) }
    PSCard {
        Text(stringResource(R.string.server_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text)
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(200); invalid = false }, singleLine = true,
            label = { Text(stringResource(R.string.server_url)) },
            placeholder = { Text("192.168.1.20:8787") },
            isError = invalid,
            supportingText = { if (invalid) Text(stringResource(R.string.server_invalid)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            shape = RoundedCornerShape(10.dp),
            colors = psFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton(stringResource(R.string.save)) {
                invalid = !vm.saveServerUrl(text)
                if (!invalid) text = vm.serverUrl
            }
            OutlineButton(stringResource(R.string.test_connection), enabled = vm.serverUrl.isNotEmpty() && !vm.testing) { vm.testServer() }
            if (vm.testing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = c.accent)
        }
        vm.serverTest?.let {
            if (it.isEmpty()) {
                val v = vm.serverVersion
                Text(
                    if (v != null) stringResource(R.string.test_ok_version, v) else stringResource(R.string.test_ok),
                    color = c.ok, fontSize = 13.sp,
                )
            } else {
                Text(stringResource(R.string.test_fail, it), color = c.bad, fontSize = 13.sp)
            }
        }
        Text(stringResource(R.string.server_note), fontSize = 13.sp, color = c.muted)
        ServerKeySection(vm)
    }
}

/** API key of a PrintSearch 0.6.0 server: with it the phone searches as the account that made it. */
@Composable
private fun ServerKeySection(vm: MainViewModel) {
    val c = PS.colors
    var key by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.server_key_title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text, modifier = Modifier.weight(1f))
            StatePill(vm.serverKeySet, stringResource(if (vm.serverKeySet) R.string.server_key_saved else R.string.server_key_none))
        }
        Text(stringResource(R.string.server_key_hint), fontSize = 13.sp, color = c.muted)
        OutlinedTextField(
            value = key, onValueChange = { key = it.take(200); invalid = false }, singleLine = true,
            label = { Text(stringResource(R.string.server_key_label)) },
            isError = invalid, supportingText = { if (invalid) Text(stringResource(R.string.server_key_invalid)) },
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(10.dp), colors = psFieldColors(), modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton(stringResource(R.string.save), enabled = key.isNotBlank()) {
                if (vm.saveServerKey(key)) key = "" else invalid = true
            }
            if (vm.serverKeySet) OutlineButton(stringResource(R.string.server_key_remove)) { vm.removeServerKey() }
        }
    }
}

@Composable
private fun ServerSitesCard(vm: MainViewModel) {
    val c = PS.colors
    PSCard {
        Text(stringResource(R.string.server_sites_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text)
        Site.PRINT.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SiteIcon(s, 22.dp)
                Text(s.label, color = c.text, modifier = Modifier.weight(1f))
                val known = vm.serverConnected[s]
                if (known != null) StatePill(known, stringResource(if (known) R.string.ps_connected else R.string.ps_notConnected))
            }
        }
    }
}

private fun LazyListScope.keyCard(vm: MainViewModel, site: Site, hint: Int, keyLabel: Int, twoFields: Boolean) {
    item { KeyCard(vm, site, hint, keyLabel, twoFields) }
}

@Composable
private fun KeyCard(vm: MainViewModel, site: Site, hint: Int, keyLabel: Int, twoFields: Boolean) {
    val c = PS.colors
    var user by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    val configured = vm.configured[site] == true
    PSCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SiteIcon(site, 22.dp)
            Text(site.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text, modifier = Modifier.weight(1f))
            StatePill(configured, stringResource(if (configured) R.string.ps_connected else R.string.ps_notConnected))
        }
        Text(stringResource(hint), fontSize = 13.sp, color = c.muted)
        if (twoFields) {
            OutlinedTextField(
                value = user, onValueChange = { user = it.take(100) }, singleLine = true,
                label = { Text(stringResource(R.string.ps_cultsUser)) }, shape = RoundedCornerShape(10.dp),
                colors = psFieldColors(), modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedTextField(
            value = key, onValueChange = { key = it.take(300) }, singleLine = true,
            label = { Text(stringResource(keyLabel)) },
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(10.dp), colors = psFieldColors(), modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton(
                stringResource(R.string.ps_saveToken),
                enabled = key.isNotBlank() && (!twoFields || user.isNotBlank()),
            ) {
                vm.saveToken(site, if (twoFields) "${user.trim()}:${key.trim()}" else key.trim())
                user = ""; key = ""
            }
            if (configured) OutlineButton(stringResource(R.string.ps_disconnect)) { vm.saveToken(site, "") }
        }
    }
}
