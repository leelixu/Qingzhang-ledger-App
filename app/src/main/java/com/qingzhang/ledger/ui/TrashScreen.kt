package com.qingzhang.ledger.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingzhang.ledger.AppViewModel
import com.qingzhang.ledger.data.TrashEntry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun TrashScreen(vm: AppViewModel, onBack: () -> Unit) {
    val data by vm.data.collectAsState()
    val ctx = LocalContext.current
    var deleteForever by remember { mutableStateOf<TrashEntry?>(null) }
    var emptyConfirm by remember { mutableStateOf(false) }
    val list = data.trash.sortedByDescending { it.deletedAt }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .background(
                Brush.verticalGradient(
                    0f to GlowIndigo.copy(alpha = 0.55f),
                    0.28f to Bg.copy(alpha = 0f),
                )
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BackHeader(
                title = "回收站",
                onBack = onBack,
                trailing = {
                    if (list.isNotEmpty()) {
                        Text(
                            "清空",
                            color = RedC,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { emptyConfirm = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                },
            )
        }

        item {
            Text(
                "删除的流水会在这里保留 ${AppViewModel.TRASH_DAYS} 天，期间可以随时恢复；超过 ${AppViewModel.TRASH_DAYS} 天将自动清除。",
                color = TextDimC,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        if (list.isEmpty()) {
            item {
                QCard(padding = 8.dp) { EmptyHint("回收站是空的") }
            }
        }

        items(list, key = { it.txn.id }) { entry ->
            val remainDays = ((entry.deletedAt + AppViewModel.TRASH_DAYS * 24L * 3600L * 1000L - System.currentTimeMillis()) / (24L * 3600L * 1000L))
                .coerceAtLeast(0L)
            val delTime = DateTimeFormatter.ofPattern("M月d日 HH:mm")
                .format(Instant.ofEpochMilli(entry.deletedAt).atZone(ZoneId.systemDefault()))
            QCard(padding = 14.dp) {
                TxnRow(txn = entry.txn, data = data, onClick = { })
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "删除于 $delTime · 还剩 $remainDays 天",
                        color = TextFaintC,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(PrimaryC.copy(alpha = 0.18f))
                            .clickable {
                                vm.restoreTxn(entry.txn.id)
                                Toast.makeText(ctx, "已恢复到流水", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text("恢复", color = PrimaryC, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { deleteForever = entry }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Text("彻底删除", color = RedC, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }

    deleteForever?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteForever = null },
            containerColor = SurfaceC,
            title = { Text("彻底删除这条记录？", color = TextMainC, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("彻底删除后将无法恢复。", color = TextDimC, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = {
                    deleteForever = null
                    vm.deleteTrashForever(entry.txn.id)
                    Toast.makeText(ctx, "已彻底删除", Toast.LENGTH_SHORT).show()
                }) { Text("彻底删除", color = RedC, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteForever = null }) { Text("取消", color = TextDimC) }
            },
        )
    }

    if (emptyConfirm) {
        AlertDialog(
            onDismissRequest = { emptyConfirm = false },
            containerColor = SurfaceC,
            title = { Text("清空回收站？", color = TextMainC, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("回收站里的 ${list.size} 条记录将被彻底删除，无法恢复。", color = TextDimC, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = {
                    emptyConfirm = false
                    vm.emptyTrash()
                    Toast.makeText(ctx, "回收站已清空", Toast.LENGTH_SHORT).show()
                }) { Text("清空", color = RedC, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { emptyConfirm = false }) { Text("取消", color = TextDimC) }
            },
        )
    }
}