package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.ui.ClubUiState
import com.example.ui.V2ViewModelActions
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalMediaAssetImage
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.util.UUID

@Composable
fun AdminPromosModule(state: ClubUiState, actions: V2ViewModelActions) {
    val lang = state.language
    var titleEn by remember { mutableStateOf("") }
    var titleAr by remember { mutableStateOf("") }
    var subtitleEn by remember { mutableStateOf("") }
    var ctaLabel by remember { mutableStateOf("Explore Now") }
    var placement by remember { mutableStateOf(PromoPlacement.HOME) }
    var priority by remember { mutableStateOf("1") }
    var audience by remember { mutableStateOf("All Players") }
    var startDate by remember { mutableStateOf("2026-11-17") }
    var endDate by remember { mutableStateOf("2026-12-31") }
    var selectedMediaId by remember { mutableStateOf("") }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(accentColor = ElectricPurple) {
                Text("Create Promotional Campaign", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text("Campaign Title (EN)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = titleAr, onValueChange = { titleAr = it }, label = { Text("عنوان الحملة (AR)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitleEn, onValueChange = { subtitleEn = it }, label = { Text("Subtitle / Body") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = ctaLabel, onValueChange = { ctaLabel = it }, label = { Text("CTA Button") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = priority, onValueChange = { priority = it.filter(Char::isDigit) }, label = { Text("Priority") }, modifier = Modifier.weight(0.6f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("Start Date") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = endDate, onValueChange = { endDate = it }, label = { Text("End Date") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = audience, onValueChange = { audience = it }, label = { Text("Target Audience") }, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PromoPlacement.entries) { p ->
                        FilterChip(selected = placement == p, onClick = { placement = p }, label = { Text(p.name) })
                    }
                }
                if (state.mediaAssets.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.mediaAssets) { m ->
                            FilterChip(selected = selectedMediaId == m.id, onClick = { selectedMediaId = if (selectedMediaId == m.id) "" else m.id }, label = { Text(m.titleEn) })
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                NeonGradientButton(
                    text = "Publish Campaign",
                    enabled = titleEn.isNotBlank(),
                    onClick = {
                        actions.upsertPromo(
                            PromoBanner(
                                id = "promo_${UUID.randomUUID().toString().take(6)}",
                                titleAr = titleAr.ifBlank { titleEn }, titleEn = titleEn,
                                subtitleAr = subtitleEn.ifBlank { "حملة ترويجية" }, subtitleEn = subtitleEn.ifBlank { "Promotional campaign" },
                                ctaAr = ctaLabel, ctaEn = ctaLabel, placement = placement,
                                priority = priority.toIntOrNull() ?: 1, active = true,
                                audience = audience, startDate = startDate, endDate = endDate,
                                mediaAssetId = selectedMediaId
                            )
                        )
                        titleEn = ""; titleAr = ""; subtitleEn = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        items(state.promoBanners, key = { it.id }) { b ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (lang == AppLanguage.AR) b.titleAr else b.titleEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                        Text("${b.placement.name} • P${b.priority} • ${b.startDate} -> ${b.endDate} • ${b.audience}", color = OneVOneTheme.colors.mutedText, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = b.active, onCheckedChange = { actions.upsertPromo(b.copy(active = it)) })
                        IconButton(onClick = { actions.deletePromo(b.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CrimsonAlert) }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminMediaLibraryModule(state: ClubUiState, actions: V2ViewModelActions) {
    var titleEn by remember { mutableStateOf("Custom Arena Banner") }
    var placement by remember { mutableStateOf(MediaPlacement.GAME_COVER) }
    var targetId by remember { mutableStateOf(GameId.BRAIN_DUEL.code) }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            actions.importAdminMedia(uri, titleEn, titleEn, placement, targetId)
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(accentColor = ElectricCyan) {
                Text("Upload & Manage Visual Media", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text("Media Label") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MediaPlacement.entries.filter { it != MediaPlacement.AVATAR }) { p ->
                        FilterChip(selected = placement == p, onClick = { placement = p }, label = { Text(p.name) })
                    }
                }
                if (placement == MediaPlacement.GAME_COVER) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.games) { g ->
                            FilterChip(selected = targetId == g.id.code, onClick = { targetId = g.id.code }, label = { Text(g.id.code) })
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                NeonGradientButton(
                    text = "Pick & Upload Image From Device",
                    icon = Icons.Default.AddPhotoAlternate,
                    onClick = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "admin_pick_media_btn"
                )
            }
        }
        items(state.mediaAssets, key = { it.id }) { asset ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))) {
                        LocalMediaAssetImage(
                            filePath = asset.filePath,
                            remoteUrl = asset.remoteUrl,
                            contentDescription = asset.titleEn,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(asset.titleEn, color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusBadge("${asset.placement.name} (${asset.targetId})", ElectricBlue)
                            if (asset.remoteUrl.startsWith("http", ignoreCase = true)) {
                                StatusBadge("CLOUD", EmeraldWin)
                            }
                        }
                    }
                    IconButton(onClick = { actions.deleteMedia(asset.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CrimsonAlert) }
                }
            }
        }
    }
}

@Composable
fun AdminHomepageCmsModule(state: ClubUiState, actions: V2ViewModelActions) {
    val isAr = state.language == AppLanguage.AR
    var subTab by remember { mutableIntStateOf(0) } // 0=Sections, 1=Versions/Publish, 2=Bottom Nav, 3=Theme Studio
    var newTitleAr by remember { mutableStateOf("") }
    var newTitleEn by remember { mutableStateOf("") }
    var newSubEn by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val labels = if (isAr) {
                listOf("الأقسام", "المسودات والنشر", "شريط التنقل", "المظهر والألوان")
            } else {
                listOf("Sections", "Draft & Publish", "Bottom Nav", "Theme Studio")
            }
            items(labels.indices.toList()) { idx ->
                FilterChip(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    label = { Text(labels[idx], maxLines = 1) },
                    modifier = Modifier.testTag("cms_subtab_$idx")
                )
            }
        }

        when (subTab) {
            1 -> AdminCmsVersionsSubPanel(state, actions)
            2 -> AdminNavigationEditorSubPanel(state, actions)
            3 -> AdminThemeEditorSubPanel(state, actions)
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    GlassCard(accentColor = ElectricPurple) {
                        Text("Add Custom Homepage Section", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                        OutlinedTextField(value = newTitleEn, onValueChange = { newTitleEn = it }, label = { Text("Section Title (EN)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = newTitleAr, onValueChange = { newTitleAr = it }, label = { Text("عنوان القسم (AR)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = newSubEn, onValueChange = { newSubEn = it }, label = { Text("Description / Text") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        NeonGradientButton(
                            text = "Add Live Homepage Card",
                            enabled = newTitleEn.isNotBlank(),
                            onClick = {
                                actions.upsertCmsSection(
                                    CmsSection(
                                        id = "cms_${UUID.randomUUID().toString().take(6)}",
                                        type = CmsSectionType.ANNOUNCEMENT_CARD,
                                        titleAr = newTitleAr.ifBlank { newTitleEn }, titleEn = newTitleEn,
                                        subtitleAr = newSubEn, subtitleEn = newSubEn,
                                        iconKey = "campaign", visible = true,
                                        sortOrder = (state.cmsSections.maxOfOrNull { it.sortOrder } ?: 8) + 1,
                                        actionRoute = "games"
                                    )
                                )
                                newTitleEn = ""; newTitleAr = ""; newSubEn = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "cms_add_section_btn"
                        )
                    }
                }
                items(state.cmsSections.sortedBy { it.sortOrder }, key = { it.id }) { sec ->
                    var editTitle by remember(sec.id, sec.titleEn) { mutableStateOf(sec.titleEn) }
                    GlassCard(accentColor = if (sec.visible) ElectricBlue else OneVOneTheme.colors.mutedText) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${sec.sortOrder}. ${sec.type.titleEn}", color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
                                Text(sec.titleAr, color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { actions.moveCmsSection(sec.id, -1) }) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = OneVOneTheme.colors.textPrimary) }
                                IconButton(onClick = { actions.moveCmsSection(sec.id, 1) }) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = OneVOneTheme.colors.textPrimary) }
                                Switch(checked = sec.visible, onCheckedChange = { actions.upsertCmsSection(sec.copy(visible = it)) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("Section Title (EN)") }, singleLine = true, modifier = Modifier.weight(1f))
                            Button(onClick = { actions.upsertCmsSection(sec.copy(titleEn = editTitle, titleAr = if (sec.titleAr.isBlank()) editTitle else sec.titleAr)) }) { Text("Save") }
                            if (sec.type == CmsSectionType.ANNOUNCEMENT_CARD || sec.type == CmsSectionType.WALLET_HIGHLIGHT) {
                                IconButton(onClick = { actions.deleteCmsSection(sec.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CrimsonAlert) }
                            }
                        }
                    }
                }
            }
        }
    }
}
