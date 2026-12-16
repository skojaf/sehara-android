/*
 * SPDX-FileCopyrightText: 2026 NeoWeb d.o.o.
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package com.owncloud.android.authentication.loginflow

import android.annotation.SuppressLint
import android.net.Uri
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
                if (view.url == url && allowsUrl(url) && Uri.parse(url).path in LOGIN_PATHS) {
                    view.evaluateJavascript(PRESERVE_LOGIN_REDIRECT, null)
                }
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

    companion object {
        private val LOGIN_PATHS = setOf("/login", "/index.php/login")

        // The branded form submits separately. Forward the original Nextcloud device approval target.
        private val PRESERVE_LOGIN_REDIRECT = """
            (() => {
                const page = new URL(window.location.href);
                const loginPaths = ['/login', '/index.php/login'];
                const grantPaths = ['/login/v2/grant', '/index.php/login/v2/grant'];

                document.addEventListener('submit', (event) => {
                    const form = event.target;
                    if (!form.matches('form.sehara-custom-form')) return;

                    const action = new URL(form.action);
                    if (form.method !== 'post' || action.origin !== page.origin ||
                        !loginPaths.includes(action.pathname)) return;

                    const nativeRedirect = document.querySelector('form.login-form input[name="redirect_url"]');
                    const redirectValue = (nativeRedirect && nativeRedirect.value) ||
                        page.searchParams.get('redirect_url');
                    if (!redirectValue) return;

                    let redirect;
                    try {
                        redirect = new URL(redirectValue, page);
                    } catch {
                        return;
                    }
                    if (redirect.origin !== page.origin || !grantPaths.includes(redirect.pathname) ||
                        !redirect.searchParams.get('stateToken')) return;

                    let field = form.querySelector('input[type="hidden"][name="redirect_url"]');
                    if (!field) {
                        field = document.createElement('input');
                        field.type = 'hidden';
                        field.name = 'redirect_url';
                        form.appendChild(field);
                    }
                    field.value = redirect.pathname + redirect.search;
                }, true);
            })();
        """.trimIndent()
    }
}
