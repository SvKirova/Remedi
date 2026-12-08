package ib.mi.remedi

object PasswordRules {
    const val MIN_LENGTH = 8
    const val MIN_DIGITS = 1
    const val MIN_SPECIAL = 1
    const val MAX_NAME_LENGTH = 80

    fun countDigits(password: String): Int =
        password.count { it.isDigit() }

    fun countSpecial(password: String): Int =
        password.count { !it.isLetterOrDigit() && !it.isWhitespace() }

    fun hasMinLength(password: String): Boolean =
        password.length >= MIN_LENGTH

    fun hasEnoughDigits(password: String): Boolean =
        countDigits(password) >= MIN_DIGITS

    fun hasEnoughSpecial(password: String): Boolean =
        countSpecial(password) >= MIN_SPECIAL
}