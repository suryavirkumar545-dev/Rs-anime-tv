package com.example

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.MyApplicationTheme

sealed class AppState {
    object Loading : AppState()
    object WebViewReady : AppState()
    data class Error(val message: String) : AppState()
}

class MainActivity : ComponentActivity() {

    private var myWebView: WebView? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var customViewContainer: FrameLayout? = null

    private val TARGET_URL = "https://rsanime03.lovable.app/"
    private val appState = mutableStateOf<AppState>(AppState.Loading)
    private val showExitDialog = mutableStateOf(false)
    private val showSettingsDialog = mutableStateOf(false)
    private val isVideoFullscreen = mutableStateOf(false)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        customViewContainer = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }
        
        val webView = WebView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                mediaPlaybackRequiresUserGesture = false
                cacheMode = WebSettings.LOAD_DEFAULT
                setSupportZoom(false)
            }
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            isFocusable = true
            isFocusableInTouchMode = true
            
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    if (appState.value !is AppState.WebViewReady) {
                        appState.value = AppState.Loading
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    appState.value = AppState.WebViewReady
                    
                    val js = """
                        (function() {
                            // Ensure focus indicators are clear on tv
                            var style = document.createElement('style');
                            style.innerHTML = '*:focus { outline: 2px solid #E50914 !important; }';
                            document.head.appendChild(style);
                        })();
                    """.trimIndent()
                    view?.evaluateJavascript(js, null)
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) {
                        appState.value = AppState.Error("Unable to load RS Anime")
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (customView != null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    customView = view
                    customViewCallback = callback
                    customViewContainer?.addView(view)
                    customViewContainer?.visibility = View.VISIBLE
                    this@apply.visibility = View.GONE
                    isVideoFullscreen.value = true
                }

                override fun onHideCustomView() {
                    if (customView == null) return
                    customViewContainer?.removeView(customView)
                    customViewContainer?.visibility = View.GONE
                    customView = null
                    customViewCallback?.onCustomViewHidden()
                    customViewCallback = null
                    this@apply.visibility = View.VISIBLE
                    isVideoFullscreen.value = false
                }
            }
        }
        myWebView = webView

        loadWebsite()

        setContent {
            MyApplicationTheme(darkTheme = true) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    
                    AndroidView(
                        factory = { context ->
                            FrameLayout(context).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                (webView.parent as? ViewGroup)?.removeView(webView)
                                (customViewContainer?.parent as? ViewGroup)?.removeView(customViewContainer)
                                addView(webView)
                                addView(customViewContainer)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    when (val state = appState.value) {
                        is AppState.Loading -> {
                            LoadingScreen()
                        }
                        is AppState.Error -> {
                            ErrorScreen(message = state.message, onRetry = { loadWebsite() })
                        }
                        is AppState.WebViewReady -> {
                        }
                    }

                    if (showExitDialog.value) {
                        ExitDialog(
                            onDismiss = { showExitDialog.value = false },
                            onExit = { finish() },
                            onSettings = {
                                showExitDialog.value = false
                                showSettingsDialog.value = true
                            }
                        )
                    }

                    if (showSettingsDialog.value) {
                        SettingsScreen(
                            onClose = { showSettingsDialog.value = false },
                            onClearCache = {
                                myWebView?.clearCache(true)
                                showSettingsDialog.value = false
                            },
                            onReload = {
                                showSettingsDialog.value = false
                                loadWebsite()
                            }
                        )
                    }
                }
                
                BackHandler {
                    handleBackPress()
                }
            }
        }
    }

    private fun loadWebsite() {
        if (isNetworkAvailable()) {
            appState.value = AppState.Loading
            myWebView?.loadUrl(TARGET_URL)
        } else {
            appState.value = AppState.Error("Please check your internet connection and try again.")
        }
    }

    private fun handleBackPress() {
        if (isVideoFullscreen.value) {
            myWebView?.webChromeClient?.onHideCustomView()
        } else if (showSettingsDialog.value) {
            showSettingsDialog.value = false
        } else if (showExitDialog.value) {
            showExitDialog.value = false
        } else if (myWebView?.canGoBack() == true) {
            myWebView?.goBack()
        } else {
            showExitDialog.value = true
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event?.action == KeyEvent.ACTION_DOWN) {
            when (keyCode) {
                KeyEvent.KEYCODE_BACK -> {
                    handleBackPress()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        myWebView?.destroy()
        super.onDestroy()
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

@Composable
fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    
    val bgColor = if (isFocused) Color(0xFF333333) else Color(0xFF222222)
    val borderColor = if (isFocused) Color(0xFFE50914) else Color.Transparent

    Box(
        modifier = modifier
            .focusable(interactionSource = interactionSource)
            .clickable(onClick = onClick)
            .background(bgColor, RoundedCornerShape(8.dp))
            .border(if (isFocused) 2.dp else 0.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun LoadingScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "RS",
            color = Color.White,
            fontSize = 64.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(32.dp))
        CircularProgressIndicator(color = Color(0xFFE50914))
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Loading RS Anime...",
            color = Color(0xFFBDBDBD),
            fontSize = 18.sp
        )
    }
}

@Composable
fun ErrorScreen(message: String, onRetry: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "No Internet Connection",
            color = Color.White,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            color = Color(0xFFBDBDBD),
            fontSize = 18.sp
        )
        Spacer(modifier = Modifier.height(32.dp))
        TvButton(
            text = "Retry",
            onClick = onRetry,
            modifier = Modifier.focusRequester(focusRequester)
        )
    }
}

@Composable
fun ExitDialog(
    onDismiss: () -> Unit,
    onExit: () -> Unit,
    onSettings: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.8f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .background(Color(0xFF111111), RoundedCornerShape(16.dp))
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Exit RS Anime?",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TvButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(focusRequester)
                )
                TvButton(
                    text = "Settings",
                    onClick = onSettings
                )
                TvButton(
                    text = "Exit",
                    onClick = onExit
                )
            }
        }
    }
}

@Composable
fun SettingsScreen(
    onClose: () -> Unit,
    onClearCache: () -> Unit,
    onReload: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.9f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .background(Color(0xFF111111), RoundedCornerShape(16.dp))
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Settings",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                text = "Website: https://rsanime03.lovable.app/",
                color = Color(0xFFBDBDBD),
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(24.dp))
            
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TvButton(
                    text = "Clear Cache",
                    onClick = onClearCache,
                    modifier = Modifier.focusRequester(focusRequester)
                )
                TvButton(
                    text = "Reload",
                    onClick = onReload
                )
                TvButton(
                    text = "Close",
                    onClick = onClose
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "RS Anime TV Version: 1.0.0",
                color = Color(0xFFBDBDBD),
                fontSize = 14.sp
            )
        }
    }
}
