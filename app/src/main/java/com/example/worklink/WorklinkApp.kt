package com.example.worklink

import android.app.Application
import android.content.Context
import com.example.worklink.data.AppContainer
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

/** Application: khởi tạo database và repository một lần cho cả tiến trình. */
class WorklinkApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.onAppStart()
        // Thư viện đọc PDF (D1) cần nạp tài nguyên font / bảng mã một lần.
        PDFBoxResourceLoader.init(applicationContext)
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as WorklinkApp).container
