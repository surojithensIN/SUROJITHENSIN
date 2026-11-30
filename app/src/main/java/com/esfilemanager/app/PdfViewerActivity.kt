package com.esfilemanager.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.esfilemanager.app.databinding.ActivityPdfViewerBinding
import java.io.File

class PdfViewerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityPdfViewerBinding
    private var renderer: PdfRenderer? = null
    private var pfd: ParcelFileDescriptor? = null
    private var currentPageIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPdfViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val file = File(intent.getStringExtra("path") ?: return finish())
        binding.toolbar.title = file.name

        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd!!)
            showPage(0)
        } catch (e: Exception) {
            Toast.makeText(this, "Cannot open PDF: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
        }

        binding.btnPrevPage.setOnClickListener {
            if (currentPageIndex > 0) showPage(currentPageIndex - 1)
        }
        binding.btnNextPage.setOnClickListener {
            val count = renderer?.pageCount ?: 0
            if (currentPageIndex + 1 < count) showPage(currentPageIndex + 1)
        }
    }

    private fun showPage(index: Int) {
        val r = renderer ?: return
        currentPageIndex = index
        val page = r.openPage(index)
        val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        binding.ivPdfPage.setImageBitmap(bmp)
        binding.tvPageInfo.text = "Page ${index + 1} / ${r.pageCount}"
    }

    override fun onDestroy() {
        renderer?.close()
        pfd?.close()
        super.onDestroy()
    }
}
