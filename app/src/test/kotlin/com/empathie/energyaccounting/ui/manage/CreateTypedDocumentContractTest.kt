package com.empathie.energyaccounting.ui.manage

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CreateTypedDocumentContractTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val contract = CreateTypedDocumentContract()

    @Test
    fun `createIntent sets ACTION_CREATE_DOCUMENT, CATEGORY_OPENABLE, explicit MIME type, and file name`() {
        val cases = listOf(
            ExportKind.PDF to "application/pdf" to "energy-accounting-report-2026-12-19.pdf",
            ExportKind.CSV to "text/csv" to "energy-accounting-2026-12-19.csv",
            ExportKind.JSON to "application/json" to "energy-accounting-backup-2026-12-19.json",
            ExportKind.DEBUG_LOG to "text/plain" to "energy-accounting-debug-2026-12-19.log",
        )

        cases.forEach { (kindAndMime, fileName) ->
            val (kind, expectedMime) = kindAndMime
            assertEquals(expectedMime, kind.mimeType)
            val intent = contract.createIntent(
                context,
                ExportDocumentSpec(mimeType = kind.mimeType, fileName = fileName),
            )
            assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.action)
            assertTrue(intent.hasCategory(Intent.CATEGORY_OPENABLE))
            assertEquals(expectedMime, intent.type)
            assertEquals(fileName, intent.getStringExtra(Intent.EXTRA_TITLE))
        }
    }

    @Test
    fun `parseResult returns Uri on RESULT_OK and null on cancel`() {
        val uri = Uri.parse("content://com.android.externalstorage.documents/document/primary:Download/report.pdf")
        val okIntent = Intent().setData(uri)

        assertEquals(uri, contract.parseResult(Activity.RESULT_OK, okIntent))
        assertNull(contract.parseResult(Activity.RESULT_CANCELED, okIntent))
        assertNull(contract.parseResult(Activity.RESULT_OK, null))
    }
}
