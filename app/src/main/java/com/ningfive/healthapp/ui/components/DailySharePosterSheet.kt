package com.ningfive.healthapp.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ningfive.healthapp.data.share.DailySharePosterRenderer
import com.ningfive.healthapp.data.share.DailyShareSnapshot
import com.ningfive.healthapp.ui.theme.AppIcons
import com.ningfive.healthapp.ui.theme.HealthColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailySharePosterSheet(
    snapshot: DailyShareSnapshot,
    onResultMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var posterBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isWorking by remember { mutableStateOf(false) }
    var inlineFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(snapshot) {
        val rendered = withContext(Dispatchers.Default) {
            DailySharePosterRenderer.renderPosterBitmap(snapshot)
        }
        posterBitmap?.recycle()
        posterBitmap = rendered
    }

    DisposableEffect(Unit) {
        onDispose {
            posterBitmap?.recycle()
            posterBitmap = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HealthColors.PageBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "生成今日打卡图片",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.TextPrimary
                    )
                    Text(
                        text = "${DailySharePosterRenderer.formatDateBadge(snapshot.date)} · 可保存至相册或分享好友",
                        fontSize = 11.sp,
                        color = HealthColors.TextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭")
                }
            }

            Spacer(Modifier.height(8.dp))

            // Poster preview container
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(HealthColors.SegmentedBg)
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                val bmp = posterBitmap
                if (bmp == null) {
                    Column(
                        modifier = Modifier.padding(vertical = 80.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = HealthColors.PrimaryGreen)
                        Spacer(Modifier.height(10.dp))
                        Text("正在生成高清打卡图片...", fontSize = 13.sp, color = HealthColors.TextSecondary)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, HealthColors.CardBorder),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "今日健康打卡海报",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (!inlineFeedback.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HealthColors.SoftGreenBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = inlineFeedback!!,
                        fontSize = 12.sp,
                        color = HealthColors.PrimaryGreenDeep,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val bmp = posterBitmap ?: return@Button
                        if (isWorking) return@Button
                        isWorking = true
                        scope.launch {
                            val res = DailySharePosterRenderer.savePosterToGallery(context, bmp, snapshot.date)
                            isWorking = false
                            res.fold(
                                onSuccess = {
                                    inlineFeedback = "已保存到系统相册「Pictures/轻卡健康」"
                                    onResultMessage("今日打卡图片已保存到系统相册")
                                },
                                onFailure = { err ->
                                    inlineFeedback = "保存失败：${err.localizedMessage ?: "请稍后重试"}"
                                }
                            )
                        }
                    },
                    enabled = posterBitmap != null && !isWorking,
                    modifier = Modifier.weight(1.15f).height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                ) {
                    Icon(AppIcons.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("保存到相册", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }

                OutlinedButton(
                    onClick = {
                        val bmp = posterBitmap ?: return@OutlinedButton
                        if (isWorking) return@OutlinedButton
                        isWorking = true
                        scope.launch {
                            val res = DailySharePosterRenderer.buildSharePosterIntent(context, bmp, snapshot.date)
                            isWorking = false
                            res.fold(
                                onSuccess = { intent ->
                                    runCatching { context.startActivity(intent) }
                                        .onFailure { err ->
                                            inlineFeedback = "无法拉起分享面板：${err.localizedMessage}"
                                        }
                                },
                                onFailure = { err ->
                                    inlineFeedback = "分享图片准备失败：${err.localizedMessage}"
                                }
                            )
                        }
                    },
                    enabled = posterBitmap != null && !isWorking,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Icon(AppIcons.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("分享给好友", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}
