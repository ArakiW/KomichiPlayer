package live.komichi.player.i18n

import android.content.Context
import androidx.activity.ComponentActivity

open class LocalizedActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageManager.wrap(newBase))
    }
}
