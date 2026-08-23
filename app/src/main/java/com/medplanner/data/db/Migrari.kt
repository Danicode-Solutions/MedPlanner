package com.medplanner.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 1 → 2: gospodarii, dispozitive si cursorul de sincronizare.
 *
 * Nicio tabela existenta nu se atinge. Datele medicale de dinainte de
 * sincronizare trec neschimbate — asta verifica MigrareBazaTest.
 *
 * SQL-ul e copiat din `schemas/…/2.json`, nu scris de mana: Room valideaza
 * schema rezultata la deschidere, iar o virgula in plus intr-un CREATE TABLE
 * scris din memorie se manifesta ca o baza care refuza sa se deschida, pe
 * telefonul cuiva, dupa o actualizare.
 */
val MIGRARE_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `gospodarii` (`id` TEXT NOT NULL, " +
                "`nume` TEXT NOT NULL, `creatDe` TEXT NOT NULL, `creatLa` INTEGER NOT NULL, " +
                "`modificatLa` INTEGER NOT NULL, `dispozitivOrigine` TEXT NOT NULL, " +
                "`sters` INTEGER NOT NULL, `sincronizatLa` INTEGER, PRIMARY KEY(`id`))"
        )

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `dispozitive` (`id` TEXT NOT NULL, " +
                "`gospodarieId` TEXT NOT NULL, `nume` TEXT NOT NULL, `tokenFCM` TEXT, " +
                "`esteIngrijitor` INTEGER NOT NULL, `ultimaSincronizare` INTEGER, " +
                "`ultimulSemnDeViata` INTEGER, `creatLa` INTEGER NOT NULL, " +
                "`modificatLa` INTEGER NOT NULL, `dispozitivOrigine` TEXT NOT NULL, " +
                "`sters` INTEGER NOT NULL, `sincronizatLa` INTEGER, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_dispozitive_gospodarieId` " +
                "ON `dispozitive` (`gospodarieId`)"
        )

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `stare_sincronizare` (`id` TEXT NOT NULL, " +
                "`cursor` INTEGER NOT NULL, `ultimaRunda` INTEGER, PRIMARY KEY(`id`))"
        )
    }
}
