package app.obtura

import android.app.Application
import app.obtura.data.EncryptedStore
import app.obtura.feedback.CrashLog
import app.obtura.data.Repository
import kotlinx.coroutines.MainScope

class ObturaApp : Application() {
    lateinit var repository: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        repository = Repository(EncryptedStore(this), MainScope()).also { it.load() }
    }
}
