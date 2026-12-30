package ai.antigem.ui.onboarding

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Optional skill packages hosted separately on GitHub so the APK stays lean and never pre-bundles them.
 */
data class OptionalSkillPackage(
    val id: String,
    val title: String,
    val subtitle: String,
    val fileName: String,
    val approxSize: String,
) {
    val downloadUrl: String
        get() = "https://raw.githubusercontent.com/manojm642009-c/MAS/main/optional_skills/$fileName"
}

val OptionalVideoEditingSkills: List<OptionalSkillPackage> = listOf(
    OptionalSkillPackage(
        id = "ai-video-editor",
        title = "AI Video Editor Skill",
        subtitle = "Optional video editing workflow skill",
        fileName = "ai-video-editor.zip",
        approxSize = "4.7 MB",
    ),
    OptionalSkillPackage(
        id = "roblox-video-automation",
        title = "Roblox Video Automation Skill",
        subtitle = "Optional automated video creation skill",
        fileName = "ROBLOX_VIDEO_AUTOMATION_SKILL.zip",
        approxSize = "2.3 MB",
    ),
)

/**
 * Popup shown during setup after environment files are installed, asking whether the user
 * would also like to download the two optional video editing skills from GitHub.
 */
@Composable
internal fun OptionalSkillsDownloadDialog(
    onDismiss: () -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selected = remember {
        mutableStateMapOf(
            "ai-video-editor" to true,
            "roblox-video-automation" to true,
        )
    }
    var downloading by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val chosen = OptionalVideoEditingSkills.filter { selected[it.id] == true }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Outlined.MovieCreation,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Optional Video Editing Skills",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Two optional video editing skills are available from GitHub (they are not built into the app). Would you like to download them too?",
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OptionalVideoEditingSkills.forEach { pkg ->
                    val checked = selected[pkg.id] == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = checked,
                                enabled = !downloading,
                                role = Role.Checkbox,
                                onValueChange = { selected[pkg.id] = it }
                            )
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null, enabled = !downloading)
                        Column(Modifier.weight(1f)) {
                            Text(pkg.title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "${pkg.subtitle} · ${pkg.approxSize}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (downloading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                statusText?.let {
                    Text(
                        text = it,
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                errorText?.let {
                    Text(
                        text = it,
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !downloading
            ) {
                Text("Skip")
            }
        },
        confirmButton = {
            Button(
                enabled = !downloading && chosen.isNotEmpty(),
                onClick = {
                    downloading = true
                    errorText = null
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            installOptionalSkills(context, chosen) { msg ->
                                statusText = msg
                            }
                        }
                        downloading = false
                        if (result == null) {
                            onDone()
                        } else {
                            errorText = result
                            statusText = null
                        }
                    }
                }
            ) {
                if (downloading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Outlined.Download, null, Modifier.size(18.dp))
                }
                Text(
                    text = if (downloading) "Downloading…" else "Download (${chosen.size})",
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    )
}

private fun installOptionalSkills(
    context: Context,
    packages: List<OptionalSkillPackage>,
    onProgress: (String) -> Unit,
): String? {
    val homeDir = File(context.filesDir, "home")
    val targetDirs = listOf(
        File(homeDir, ".gemini/antigravity-cli/skills"),
        File(homeDir, ".claude/skills"),
    )
    targetDirs.forEach { it.mkdirs() }

    for (pkg in packages) {
        val tempZip = File(context.cacheDir, pkg.fileName)
        try {
            onProgress("Downloading ${pkg.title}…")
            val conn = (URL(pkg.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "MAS-Android")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return "Could not download ${pkg.title} (HTTP $code). You can skip and download it later from GitHub."
            }
            conn.inputStream.use { input ->
                FileOutputStream(tempZip).use { output -> input.copyTo(output) }
            }
            conn.disconnect()

            onProgress("Extracting ${pkg.title}…")
            for (destRoot in targetDirs) {
                extractZipSafely(tempZip, destRoot)
            }
        } catch (e: Exception) {
            return "Download failed for ${pkg.title}: ${e.message ?: "unknown error"}"
        } finally {
            runCatching { tempZip.delete() }
        }
    }
    return null
}

private fun extractZipSafely(zipFile: File, destDir: File) {
    val canonicalRoot = destDir.canonicalFile
    val rootPrefix = canonicalRoot.path + File.separator
    var extractedBytes = 0L
    val maxTotalBytes = 100L * 1024L * 1024L

    ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
        var entry = zis.nextEntry
        val buffer = ByteArray(8192)
        while (entry != null) {
            val outFile = File(canonicalRoot, entry.name).canonicalFile
            if (!outFile.path.startsWith(rootPrefix) && outFile != canonicalRoot) {
                throw SecurityException("Blocked unsafe zip path: ${entry.name}")
            }
            if (entry.isDirectory) {
                outFile.mkdirs()
            } else {
                outFile.parentFile?.mkdirs()
                FileOutputStream(outFile).use { fos ->
                    var len = zis.read(buffer)
                    while (len > 0) {
                        extractedBytes += len
                        if (extractedBytes > maxTotalBytes) {
                            throw SecurityException("Skill archive exceeded safety extraction limit")
                        }
                        fos.write(buffer, 0, len)
                        len = zis.read(buffer)
                    }
                }
            }
            zis.closeEntry()
            entry = zis.nextEntry
        }
    }
}
