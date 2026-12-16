/*
 * SPDX-FileCopyrightText: 2026 NeoWeb d.o.o.
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package com.owncloud.android.authentication.loginflow

import android.annotation.SuppressLint
import android.view.View
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.owncloud.android.databinding.AccountSetupWebviewBinding

class EmbeddedLoginPage(
    private val binding: AccountSetupWebviewBinding,
    private val allowsUrl: (String) -> Boolean,
    private val onPageReady: () -> Unit,
    private val onError: () -> Unit
) {
    @SuppressLint("SetJavaScriptEnabled")
    fun open(url: String) {
        val view = binding.loginWebview
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { root, insets ->
            val safeArea = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            root.updatePadding(left = safeArea.left, top = safeArea.top, right = safeArea.right, bottom = safeArea.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)

        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val allowed = allowsUrl(request.url.toString())
                if (!allowed && request.isForMainFrame) {
                    onError()
                }
                return !allowed
            }

            override fun onPageFinished(view: WebView, url: String) {
                binding.loginWebviewProgressBar.visibility = View.GONE
                onPageReady()
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) {
                    onError()
                }
            }
        }
        view.visibility = View.VISIBLE
        view.loadUrl(url)
    }
}
