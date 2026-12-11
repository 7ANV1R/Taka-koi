package com.takakoi.app.core

// ponytail: owner's own identifiers hardcoded for v1; move to a settings screen when a second user exists.
object Owner {
    const val BKASH = "01731101392"
    val ownPayeeNames = setOf("md tanvirul islam", "tanvir citybank")
    fun isOwnPayee(name: String) = name.trim().lowercase() in ownPayeeNames
    fun isOwnBkash(maskedNumber: String) = maskedNumber.takeLast(4) == BKASH.takeLast(4)
}
