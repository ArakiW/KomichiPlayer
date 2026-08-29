package live.komichi.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import live.komichi.player.i18n.AppLanguage
import live.komichi.player.ui.theme.Asphalt
import live.komichi.player.ui.theme.AsphaltDeep
import live.komichi.player.ui.theme.KomichiRed
import live.komichi.player.ui.theme.KomichiYellow
import live.komichi.player.ui.theme.TextPrimary
import live.komichi.player.ui.theme.TextSecondary

/** Mandatory first-launch language choice. Native language names stay untranslated. */
@Composable
fun LanguageSelectionScreen(onSelect: (AppLanguage) -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Asphalt, AsphaltDeep, Asphalt))
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("四时小路 KOMICHI", color = KomichiRed, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "选择语言 · Choose language · 言語を選択 · 選擇語言",
                color = TextSecondary,
                textAlign = TextAlign.Center,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(22.dp))
            AppLanguage.entries.forEach { language ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AsphaltDeep,
                    border = androidx.compose.foundation.BorderStroke(1.dp, KomichiRed.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                        .clickable { onSelect(language) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(language.nativeName, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("›", color = KomichiYellow, fontSize = 24.sp)
                    }
                }
            }
        }
    }
}
