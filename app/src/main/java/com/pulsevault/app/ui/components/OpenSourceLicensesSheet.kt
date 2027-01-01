package com.pulsevault.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.ui.theme.LocalPulseVaultColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenSourceLicensesSheet(
    onDismiss: () -> Unit
) {
    val palette = LocalPulseVaultColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = palette.cardSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Text(
                text = lString(R.string.licenses_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )
            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LicenseBlock(
                    title = "SQLCipher Community Edition (BSD 3-Clause)",
                    body = SQLCIPHER_NOTICE
                )
                LicenseBlock(
                    title = "OpenSSL (SSLeay / Eric Young & Tim Hudson)",
                    body = OPENSSL_NOTICE
                )
                LicenseBlock(
                    title = "SQLite (Public Domain)",
                    body = SQLITE_NOTICE
                )
                LicenseBlock(
                    title = "AndroidX, Room, Jetpack Compose, Glance, Health Connect (Apache-2.0)",
                    body = APACHE2_NOTICE
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LicenseBlock(title: String, body: String) {
    val palette = LocalPulseVaultColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.cardSubtle,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.accent
            )
            Text(
                text = body,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = palette.inkSecondary
            )
        }
    }
}

private const val SQLCIPHER_NOTICE = """Copyright (c) 2008-2026, ZETETIC, LLC.
All rights reserved.

Redistribution and use in source and binary forms, with or without modification, are permitted provided that the following conditions are met:

* Redistributions of source code must retain the above copyright notice, this list of conditions and the following disclaimer.
* Redistributions in binary form must reproduce the above copyright notice, this list of conditions and the following disclaimer in the documentation and/or other materials provided with the distribution.
* Neither the name of ZETETIC LLC nor the names of its contributors may be used to endorse or promote products derived from this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY ZETETIC LLC ''AS IS'' AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED."""

private const val OPENSSL_NOTICE = """This product includes software developed by the OpenSSL Project for use in the OpenSSL Toolkit (https://www.openssl.org/).

This product includes cryptographic software written by Eric Young (eay@cryptsoft.com).
This product includes software written by Tim Hudson (tjh@cryptsoft.com).

Licensed under the Apache License, Version 2.0 (OpenSSL 3.x) / OpenSSL-SSLeay legacy attribution preserved as required."""

private const val SQLITE_NOTICE = """SQLite is in the Public Domain.
The authors disclaim copyright to the SQLite source code. In place of a legal notice, here is a blessing: May you do good and not evil; May you find forgiveness for yourself and forgive others; May you share freely, never taking more than you give."""

private const val APACHE2_NOTICE = """Licensed under the Apache License, Version 2.0 (the "License"); you may not use these libraries except in compliance with the License. You may obtain a copy of the License at:
http://www.apache.org/licenses/LICENSE-2.0

Components include: AndroidX Core, Lifecycle, Activity Compose, Jetpack Compose UI/Material3, Room, SQLite KTX, Biometric, Glance AppWidget, Health Connect Client, Kotlinx Coroutines, and Zip4j (net.lingala.zip4j:zip4j)."""
