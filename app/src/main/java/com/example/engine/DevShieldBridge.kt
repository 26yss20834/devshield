package com.example.engine

import android.webkit.JavascriptInterface

interface DevShieldBridgeListener {
    fun onConsoleLog(level: String, message: String, source: String, line: Int)
    fun onNetworkEvent(json: String)
    fun onPopupBlocked(url: String)
    fun onCosmeticHidden(count: Int)
    fun onElementPicked(selector: String)
    fun onDomTreeReady(json: String)
    fun onElementDetailReady(json: String)
    fun onStorageReady(scope: String, json: String)
}

class DevShieldBridge(
    private val listener: DevShieldBridgeListener,
) {
    @JavascriptInterface
    fun postConsole(level: String?, message: String?, source: String?, line: Int) {
        listener.onConsoleLog(
            level = level ?: "log",
            message = message ?: "",
            source = source ?: "",
            line = line,
        )
    }

    @JavascriptInterface
    fun postNetwork(json: String?) {
        if (!json.isNullOrBlank()) {
            listener.onNetworkEvent(json)
        }
    }

    @JavascriptInterface
    fun postPopupBlocked(url: String?) {
        listener.onPopupBlocked(url ?: "about:blank")
    }

    @JavascriptInterface
    fun postCosmeticHidden(count: Int) {
        listener.onCosmeticHidden(count)
    }

    @JavascriptInterface
    fun postElementPicked(selector: String?) {
        if (!selector.isNullOrBlank()) {
            listener.onElementPicked(selector)
        }
    }

    @JavascriptInterface
    fun postDomTree(json: String?) {
        if (!json.isNullOrBlank()) {
            listener.onDomTreeReady(json)
        }
    }

    @JavascriptInterface
    fun postElementDetail(json: String?) {
        if (!json.isNullOrBlank()) {
            listener.onElementDetailReady(json)
        }
    }

    @JavascriptInterface
    fun postStorage(scope: String?, json: String?) {
        listener.onStorageReady(scope ?: "LOCAL", json ?: "[]")
    }
}
