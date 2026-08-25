/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.clients.plugins.preview.ui

import android.graphics.Color
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.android.filesapp.shared.File

/** Preview component for text and HTML formats that dynamically renders streams in a [WebView]. */
@Composable
fun WebViewPreview(file: File, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val backgroundColorInt = colorScheme.surface.toArgb()

    HtmlWebViewContent(
        htmlContent = null, // TODO: Load file content bytes dynamically in upcoming patch
        file = file,
        backgroundColorInt = backgroundColorInt,
        modifier = modifier,
    )
}

/** Renders the HTML string inside an [AndroidView] using a restricted [WebView]. */
@Composable
private fun HtmlWebViewContent(
    htmlContent: String?,
    file: File,
    backgroundColorInt: Int,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when {
            htmlContent == null -> CircularProgressIndicator()
            else -> {
                AndroidView(
                    factory = { context ->
                        WebView(context).apply {
                            setBackgroundColor(Color.TRANSPARENT)
                            settings.apply {
                                allowContentAccess =
                                    true // Allow loading content:// URIs exposed by providers
                                allowFileAccess =
                                    false // Prevent access to the local file system (file://)
                                allowFileAccessFromFileURLs =
                                    false // Prevent JS in a file:// URL from accessing other local files
                                allowUniversalAccessFromFileURLs =
                                    false // Prevent JS in a file:// URL from accessing any origin
                                blockNetworkLoads = true // Disable network requests from WebView
                                saveFormData = false
                                builtInZoomControls = true
                                displayZoomControls = false
                                javaScriptEnabled = false // Completely disable JS execution for security
                                cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
                            }

                            webViewClient =
                                object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        // Block all hyperlink navigation to prevent escaping the
                                        // preview layout
                                        return true
                                    }
                                }
                        }
                    },
                    update = { webView ->
                        webView.setBackgroundColor(backgroundColorInt)
                        val content = htmlContent
                        if (webView.tag != content && content != null) {
                            webView.tag = content
                            // Pass the exact MIME type to the WebView without any
                            // "text/html" fallback coercion. This guarantees that
                            // the Chromium rendering engine correctly identifies and
                            // parses web archives (MHTML), emails (EML), and plain
                            // text using their native formats.
                            val mime = file.mimeType.value

                            webView.loadDataWithBaseURL(null, content, mime, "utf-8", null)
                        }
                    },
                    onRelease = { webView ->
                        webView.tag = null
                        webView.destroy()
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
