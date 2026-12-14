package com.pitaka.app.data.local

import androidx.room.migration.Migration

/**
 * Registry of explicit Room schema migrations.
 *
 * Every schema version bump must append a verified Migration here rather than
 * relying on destructive migration so user financial records are never lost.
 */
object PitakaMigrations {
    val ALL: Array<Migration> = emptyArray()
}
