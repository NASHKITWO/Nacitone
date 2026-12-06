package timber.log

/** Pengganti Timber untuk JVM: lapisan data memakai Timber, aplikasi desktop cukup mencetak ke stderr. */
object Timber {
    var enabled: Boolean = false

    fun d(message: String, vararg args: Any?) {
        if (enabled) System.err.println("D: $message")
    }

    fun w(message: String, vararg args: Any?) {
        if (enabled) System.err.println("W: $message")
    }

    fun e(error: Throwable?, message: String, vararg args: Any?) {
        System.err.println("E: $message ${error?.message.orEmpty()}")
    }
}
