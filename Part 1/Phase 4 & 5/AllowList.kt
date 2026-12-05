package com.fleetpoc.test

import android.content.Context

/**
 * Phase 4: the allow-list. In Part 1 it holds exactly ONE number: the peer you typed in.
 * Every dial request goes through check() (CallPlacer calls it both when a call is scheduled and again when the alarm fires).
 * Anything that is not the peer is refused and logged. Nothing else in the app places calls.
 *
 * Matching rule (ESTIMATE, written for Indian 10-digit numbers): keep only the digits, then compare the LAST 10 digits.
 * So "+91 98765 43210", "09876543210" and "9876543210" are the same number. Part 2 needs proper E.164 handling.
 *
 * Extra safety (these are NOT part of the master plan; they only make a typing mistake harmless):
 *  - the peer must have at least 8 digits, so a short code such as an emergency number can never be saved as the peer;
 *  - the text to dial may contain only digits, spaces, "+", "-" and brackets: no "*", no "#" (no USSD or service codes).
 */
object AllowList {

    private const val KEY_PEER = "peer_number"
    private const val MIN_DIGITS = 8
    private val allowedChars = Regex("^[0-9+ ()\\-]+$")

    fun digits(raw: String): String = raw.filter { it.isDigit() }

    fun key(raw: String): String {
        val d = digits(raw)
        return if (d.length > 10) d.takeLast(10) else d
    }

    /** "...1234" for logs. Full numbers are never written to the log or the CSV. */
    fun mask(raw: String?): String {
        val d = digits(raw ?: "")
        return if (d.isEmpty()) "(none)" else "..." + d.takeLast(4)
    }

    fun peer(context: Context): String =
        CallStore.prefs(context).getString(KEY_PEER, "") ?: ""

    /** Saves the peer. Returns null on success, or the reason it was not saved. */
    fun setPeer(context: Context, raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty() || !allowedChars.matches(text)) return "Peer number may contain only digits, spaces, +, - and brackets."
        if (digits(text).length < MIN_DIGITS) return "Peer number must have at least $MIN_DIGITS digits."
        CallStore.prefs(context).edit().putString(KEY_PEER, text).apply()
        return null
    }

    /** null = allowed. Otherwise the reason for refusing. */
    fun check(context: Context, target: String): String? {
        val peer = peer(context)
        if (peer.isEmpty()) return "no peer number is saved"
        val text = target.trim()
        if (text.isEmpty()) return "no number given"
        if (!allowedChars.matches(text)) return "number contains characters that are not allowed"
        if (digits(text).length < MIN_DIGITS) return "number is too short"
        if (key(text) != key(peer)) return "number is not the peer number"
        return null
    }
}
