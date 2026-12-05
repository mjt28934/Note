package com.mjt.pocketnotes.util

/** "1 note" / "3 notes" so counts never read awkwardly. */
fun noteCount(count: Int): String = if (count == 1) "1 note" else "$count notes"
