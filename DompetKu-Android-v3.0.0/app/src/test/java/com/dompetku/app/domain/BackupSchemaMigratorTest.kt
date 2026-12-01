package com.dompetku.app.domain

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class BackupSchemaMigratorTest {

    private val jakarta = ZoneId.of("Asia/Jakarta")

    private val legacyV1WithPinAndPlaceholderBudget = """
        {
          "pockets": [
            {"id": "p_cash", "name": "Tunai", "icon": "💵", "color": "#0B6E4F", "initialBalance": 0, "archived": false, "shared": false}
          ],
          "categories": [
            {"id": "c_food", "name": "Makanan", "type": "expense", "icon": "🍜", "color": "#F97316"}
          ],
          "transactions": [
            {"id": "t_1", "date": "2026-11-30", "time": "12:30", "type": "expense", "amount": 25000, "pocketId": "p_cash", "categoryId": "c_food", "subcat": "Makan Siang", "note": "Nasi Padang", "tags": ["#kantor"]}
          ],
          "budgets": {
            "overall": 4500000,
            "byCategory": {"c_food": 1500000}
          },
          "settings": {
            "dark": true,
            "pin": "1234"
          }
        }
    """.trimIndent()

    @Test
    fun migratesV1ToV3_extractsAndStripsPlaintextPin_andSeedsDefaultRp5875000Budget() {
        val result = BackupSchemaMigrator.validateAndMigrate(legacyV1WithPinAndPlaceholderBudget, jakarta)
        assertTrue(result is MigrationResult.Success)
        val ok = result as MigrationResult.Success
        assertEquals(1, ok.sourceSchemaVersion)
        assertEquals("1234", ok.extractedLegacyPin)

        val migrated = JSONObject(ok.migratedPayloadJson)
        assertEquals(3, migrated.getInt("schemaVersion"))
        // Plaintext PIN must be stripped from persisted settings!
        assertFalse(migrated.getJSONObject("settings").has("pin"))

        // Unmodified placeholder 4.5M upgrades cleanly to default Rp 5.875.000 + 13 lines
        val budgets = migrated.getJSONObject("budgets")
        assertEquals(5_875_000L, budgets.getJSONObject("byTimeframe").getJSONObject("monthly").getLong("overall"))
        assertEquals(13, budgets.getJSONArray("monthlyLines").length())
    }

    @Test
    fun preservesUserCustomizedMonthlyBudgetDuringV2ToV3Migration() {
        val customV2 = """
            {
              "schemaVersion": 2,
              "pockets": [{"id": "p_cash", "name": "Tunai", "icon": "💵", "color": "#0B6E4F", "initialBalance": 0}],
              "categories": [{"id": "c_food", "name": "Makanan", "type": "expense", "icon": "🍜", "color": "#F97316"}],
              "transactions": [],
              "budgets": {
                "byTimeframe": {
                  "monthly": {"overall": 7250000, "byCategory": {"c_food": 2000000}}
                }
              },
              "settings": {"dark": false}
            }
        """.trimIndent()

        val res = BackupSchemaMigrator.validateAndMigrate(customV2, jakarta) as MigrationResult.Success
        assertNull(res.extractedLegacyPin)
        val migrated = JSONObject(res.migratedPayloadJson)
        val monthly = migrated.getJSONObject("budgets").getJSONObject("byTimeframe").getJSONObject("monthly")
        assertEquals(7_250_000L, monthly.getLong("overall"))
        assertTrue(migrated.getJSONObject("budgets").getBoolean("monthlyCustomized"))
    }

    @Test
    fun envelopeRoundTrip_validatesChecksum_stripsPin_andRejectsTamperedOrFutureSchema() {
        val wrapped = BackupSchemaMigrator.wrapWithEnvelope(legacyV1WithPinAndPlaceholderBudget, appVersion = "3.0.0")
        assertFalse(wrapped.contains("\"pin\""))

        val ok = BackupSchemaMigrator.validateAndMigrate(wrapped, jakarta)
        assertTrue(ok is MigrationResult.Success)

        val tampered = wrapped.replace("25000", "99999")
        val badHash = BackupSchemaMigrator.validateAndMigrate(tampered, jakarta)
        assertEquals(MigrationErrorCode.CHECKSUM_MISMATCH, (badHash as MigrationResult.Error).code)

        val future = BackupSchemaMigrator.validateAndMigrate("""{"schemaVersion": 99, "pockets": [], "transactions": []}""", jakarta)
        assertEquals(MigrationErrorCode.NEWER_SCHEMA, (future as MigrationResult.Error).code)
    }
}
