package com.qmdl.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.qmdl.android.BuildConfig
import com.qmdl.android.ui.liquid.LiquidGlassCard
import com.qmdl.android.ui.liquid.LocalLiquidDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
  backendVersion: String?,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val isDark = LocalLiquidDark.current
  val sheetBg = if (isDark) Color(0xFF0E1A22) else Color(0xFFF3FAF7)

  fun openUrl(url: String) {
    runCatching {
      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
      Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show()
    }
  }

  fun copyText(label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    if (cm != null) {
      cm.setPrimaryClip(ClipData.newPlainText(label, text))
      Toast.makeText(context, "已复制：$text", Toast.LENGTH_SHORT).show()
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = sheetBg,
    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // App Identity Badge
      Box(
        modifier = Modifier
          .size(68.dp)
          .clip(CircleShape)
          .background(
            Brush.linearGradient(
              listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.tertiary,
              ),
            ),
          ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          Icons.Rounded.MusicNote,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(34.dp),
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text("QMDL Android", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        Text(
          "v${BuildConfig.VERSION_NAME} · Liquid Glass · CLI ${backendVersion?.ifBlank { "内置" } ?: "内置"}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          "基于 AndroidLiquidGlass 与 qm-dl-RS Rust 引擎打造的原生音乐下载与播放客户端，支持无损音质、元数据标签/高清封面写入与逐行双语同步歌词。",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(top = 4.dp),
        )
      }

      // Author Contact Card
      LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("开发者与联系", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          AboutLinkRow(
            icon = Icons.Rounded.Code,
            title = "Hotsteel2901@github",
            subtitle = "https://github.com/Hotsteel2901",
            onOpen = { openUrl("https://github.com/Hotsteel2901") },
            onCopy = { copyText("github", "Hotsteel2901") },
          )
          AboutLinkRow(
            icon = Icons.Rounded.Email,
            title = "i.r.hotsteel@gmail.com",
            subtitle = "发送邮件反馈问题或建议",
            onOpen = { openUrl("mailto:i.r.hotsteel@gmail.com") },
            onCopy = { copyText("email", "i.r.hotsteel@gmail.com") },
          )
        }
      }

      // Open-Source Repositories Card
      LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("开源仓库与致谢", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          AboutLinkRow(
            icon = Icons.Rounded.OpenInNew,
            title = "qmdl-android",
            subtitle = "Android 前端（Jetpack Compose + Liquid Glass）",
            onOpen = { openUrl("https://github.com/Hotsteel2901/qmdl-android") },
            onCopy = { copyText("repo", "https://github.com/Hotsteel2901/qmdl-android") },
          )
          AboutLinkRow(
            icon = Icons.Rounded.OpenInNew,
            title = "qm-dl-RS",
            subtitle = "Rust 后端引擎（元数据写入 / 逐行歌词 / 匿名镜像）",
            onOpen = { openUrl("https://github.com/Hotsteel2901/qm-dl-RS") },
            onCopy = { copyText("backend", "https://github.com/Hotsteel2901/qm-dl-RS") },
          )
          AboutLinkRow(
            icon = Icons.Rounded.OpenInNew,
            title = "AndroidLiquidGlass",
            subtitle = "Kyant0 实时光学折射液态玻璃视觉引擎",
            onOpen = { openUrl("https://github.com/Kyant0/AndroidLiquidGlass") },
            onCopy = { copyText("liquid", "https://github.com/Kyant0/AndroidLiquidGlass") },
          )
        }
      }

      Text(
        "本应用以 AGPL-3.0-or-later 开源，仅供个人学习与技术研究使用。",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      Spacer(Modifier.height(18.dp))
    }
  }
}

@Composable
private fun AboutLinkRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onOpen: () -> Unit,
  onCopy: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
      .padding(horizontal = 10.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
      Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
      Icon(Icons.Rounded.ContentCopy, contentDescription = "复制", modifier = Modifier.size(16.dp))
    }
    IconButton(onClick = onOpen, modifier = Modifier.size(32.dp)) {
      Icon(Icons.Rounded.OpenInNew, contentDescription = "打开", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
    }
  }
}
