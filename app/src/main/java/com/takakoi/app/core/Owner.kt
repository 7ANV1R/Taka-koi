package com.takakoi.app.core

/**
 * Who "you" are, so money moving between your own accounts is spotted. Set by the owner in Settings;
 * nothing personal lives in code.
 */
data class Owner(val walletNumbers: Set<String> = emptySet(), val names: Set<String> = emptySet()) {
    fun isOwnPayee(name: String) = names.any { it.trim().equals(name.trim(), ignoreCase = true) }
    /** Banks show only the last digits of a wallet number. */
    fun isOwnWallet(maskedNumber: String) = walletNumbers.any { it.length >= 4 && it.takeLast(4) == maskedNumber.takeLast(4) }
}
