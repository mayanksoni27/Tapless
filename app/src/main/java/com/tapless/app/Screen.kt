package com.tapless.app

import android.view.accessibility.AccessibilityNodeInfo

/** Screen ko text mein badalta hai taaki AI padh sake. Private screens par ruk jata hai. */
object Screen {
    private val BLOCKED = listOf(
        "phonepe", "paisa", "paytm", "npci", "bhim", "upi", "bank", "sbi", "icici", "hdfc",
        "axis", "kotak", "pnb", "wallet", "gpay", "amazonpay", "mobikwik", "groww", "zerodha",
        "authenticator", "passwordmanager", "keepass", "bitwarden", "lastpass", "1password"
    )

    class Snap(
        val pkg: String,
        val text: String,
        val nodes: Map<Int, AccessibilityNodeInfo>,
        val sensitive: Boolean
    )

    fun isBlocked(pkg: String): Boolean {
        val p = pkg.lowercase()
        return BLOCKED.any { p.contains(it) }
    }

    fun capture(root: AccessibilityNodeInfo?): Snap? {
        if (root == null) return null
        val sb = StringBuilder()
        val map = HashMap<Int, AccessibilityNodeInfo>()
        var sensitive = false
        var id = 0

        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 25 || id >= 150) return
            if (n.isPassword) sensitive = true
            if (n.isVisibleToUser) {
                val label = (n.text?.toString() ?: n.contentDescription?.toString() ?: n.hintText?.toString() ?: "")
                    .replace("\n", " ").take(60)
                val interactive = n.isClickable || n.isLongClickable || n.isEditable || n.isScrollable || n.isCheckable
                if (interactive || label.isNotBlank()) {
                    val flags = ArrayList<String>()
                    if (n.isClickable) flags.add("click")
                    if (n.isLongClickable) flags.add("long")
                    if (n.isEditable) flags.add("edit")
                    if (n.isScrollable) flags.add("scroll")
                    if (n.isCheckable) flags.add(if (n.isChecked) "checked" else "unchecked")
                    id++
                    map[id] = n
                    sb.append('[').append(id).append("] ")
                        .append(n.className?.toString()?.substringAfterLast('.') ?: "View")
                    if (label.isNotBlank()) sb.append(" \"").append(label).append('"')
                    if (flags.isNotEmpty()) sb.append(" (").append(flags.joinToString(",")).append(')')
                    sb.append('\n')
                }
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }

        walk(root, 0)
        return Snap(root.packageName?.toString() ?: "?", sb.toString(), map, sensitive)
    }
}
