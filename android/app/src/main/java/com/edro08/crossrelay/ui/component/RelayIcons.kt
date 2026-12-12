package com.edro08.crossrelay.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Crisp 24x24 Lucide-style vector icons matching `docs/mockups/ui_mockup_android.html`.
 */
object RelayIcons {
    private fun strokeIcon(
        name: String,
        strokeWidth: Float = 2f,
        vararg paths: String
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        )
        paths.forEach { d ->
            builder.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                stroke = SolidColor(Color.White),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
        return builder.build()
    }

    private fun fillIcon(
        name: String,
        vararg paths: String
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        )
        paths.forEach { d ->
            builder.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = SolidColor(Color.White)
            )
        }
        return builder.build()
    }

    val SendPlane: ImageVector by lazy {
        strokeIcon(
            "SendPlane",
            2f,
            "M22 2 L11 13",
            "M22 2 L15 22 L11 13 L2 9 Z"
        )
    }

    val DownloadTray: ImageVector by lazy {
        strokeIcon(
            "DownloadTray",
            2f,
            "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
            "M7 10 L12 15 L17 10",
            "M12 15 L12 3"
        )
    }

    val UploadTray: ImageVector by lazy {
        strokeIcon(
            "UploadTray",
            2f,
            "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
            "M17 8 L12 3 L7 8",
            "M12 3 L12 15"
        )
    }

    val Monitor: ImageVector by lazy {
        strokeIcon(
            "Monitor",
            2f,
            "M4 3 H20 A2 2 0 0 1 22 5 V15 A2 2 0 0 1 20 17 H4 A2 2 0 0 1 2 15 V5 A2 2 0 0 1 4 3 Z",
            "M8 21 H16",
            "M12 17 V21"
        )
    }

    val Clock: ImageVector by lazy {
        strokeIcon(
            "Clock",
            2f,
            "M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3 Z",
            "M12 7 V12 L15 14"
        )
    }

    val SettingsGear: ImageVector by lazy {
        strokeIcon(
            "SettingsGear",
            1.9f,
            "M12 9 A3 3 0 1 0 12 15 A3 3 0 1 0 12 9 Z",
            "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"
        )
    }

    val SettingsSliders: ImageVector by lazy {
        strokeIcon(
            "SettingsSliders",
            2f,
            "M4 7 H6.8",
            "M9 4.8 A2.2 2.2 0 1 0 9 9.2 A2.2 2.2 0 1 0 9 4.8 Z",
            "M11.2 7 H20",
            "M4 17 H12.8",
            "M15 14.8 A2.2 2.2 0 1 0 15 19.2 A2.2 2.2 0 1 0 15 14.8 Z",
            "M17.2 17 H20"
        )
    }

    val ArrowBack: ImageVector by lazy {
        strokeIcon(
            "ArrowBack",
            2f,
            "M19 12 H5",
            "M12 19 L5 12 L12 5"
        )
    }

    val Trash: ImageVector by lazy {
        strokeIcon(
            "Trash",
            2f,
            "M3 6 H21",
            "M19 6 L18 20 A2 2 0 0 1 16 22 H8 A2 2 0 0 1 6 20 L5 6",
            "M10 11 V17",
            "M14 11 V17",
            "M9 6 V4 A1 1 0 0 1 10 3 H14 A1 1 0 0 1 15 4 V6"
        )
    }

    val FileDoc: ImageVector by lazy {
        strokeIcon(
            "FileDoc",
            2f,
            "M14 2 H6 A2 2 0 0 0 4 4 V20 A2 2 0 0 0 6 22 H18 A2 2 0 0 0 20 20 V8 Z",
            "M14 2 V8 H20"
        )
    }

    val FilePlus: ImageVector by lazy {
        strokeIcon(
            "FilePlus",
            2f,
            "M14 2 H6 A2 2 0 0 0 4 4 V20 A2 2 0 0 0 6 22 H18 A2 2 0 0 0 20 20 V8 Z",
            "M14 2 V8 H20",
            "M12 18 V12",
            "M9 15 H15"
        )
    }

    val Folder: ImageVector by lazy {
        strokeIcon(
            "Folder",
            2f,
            "M22 19 A2 2 0 0 1 20 21 H4 A2 2 0 0 1 2 19 V5 A2 2 0 0 1 4 3 H9 L11 6 H20 A2 2 0 0 1 22 8 Z"
        )
    }

    val FolderPlus: ImageVector by lazy {
        strokeIcon(
            "FolderPlus",
            2f,
            "M22 19 A2 2 0 0 1 20 21 H4 A2 2 0 0 1 2 19 V5 A2 2 0 0 1 4 3 H9 L11 6 H20 A2 2 0 0 1 22 8 Z",
            "M12 11 V17",
            "M9 14 H15"
        )
    }

    val ArrowUp: ImageVector by lazy {
        strokeIcon(
            "ArrowUp",
            2.2f,
            "M12 19 V5",
            "M5 12 L12 5 L19 12"
        )
    }

    val ArrowDown: ImageVector by lazy {
        strokeIcon(
            "ArrowDown",
            2.2f,
            "M12 5 V19",
            "M19 12 L12 19 L5 12"
        )
    }

    val Check: ImageVector by lazy {
        strokeIcon(
            "Check",
            2.6f,
            "M20 6 L9 17 L4 12"
        )
    }

    val Close: ImageVector by lazy {
        strokeIcon(
            "Close",
            2.2f,
            "M18 6 L6 18",
            "M6 6 L18 18"
        )
    }

    val Search: ImageVector by lazy {
        strokeIcon(
            "Search",
            2f,
            "M11 3 A8 8 0 1 0 11 19 A8 8 0 1 0 11 3 Z",
            "M21 21 L16.65 16.65"
        )
    }

    val Filter: ImageVector by lazy {
        strokeIcon(
            "Filter",
            2f,
            "M22 3 H2 L10 12.46 V19 L14 21 V12.46 L22 3 Z"
        )
    }

    val EditPencil: ImageVector by lazy {
        strokeIcon(
            "EditPencil",
            2f,
            "M12 20 H21",
            "M16.5 3.5 A2.12 2.12 0 0 1 19.5 6.5 L7 19 L3 20 L4 16 Z"
        )
    }

    val Plus: ImageVector by lazy {
        strokeIcon(
            "Plus",
            2.2f,
            "M12 5 V19",
            "M5 12 H19"
        )
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon(
            "ChevronDown",
            2.2f,
            "M6 9 L12 15 L18 9"
        )
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon(
            "ChevronRight",
            2f,
            "M9 18 L15 12 L9 6"
        )
    }

    val WindowsLogo: ImageVector by lazy {
        fillIcon(
            "WindowsLogo",
            "M3 5.5L10.5 4.4V11.4H3V5.5ZM11.6 4.2L21 2.9V11.4H11.6V4.2ZM3 12.6H10.5V19.6L3 18.5V12.6ZM11.6 12.6H21V21.1L11.6 19.8V12.6Z"
        )
    }

    val LinuxTerminal: ImageVector by lazy {
        strokeIcon(
            "LinuxTerminal",
            2f,
            "M4 17 L10 11 L4 5",
            "M12 19 H20"
        )
    }

    val Phone: ImageVector by lazy {
        strokeIcon(
            "Phone",
            2f,
            "M7 2 H17 A2 2 0 0 1 19 4 V20 A2 2 0 0 1 17 22 H7 A2 2 0 0 1 5 20 V4 A2 2 0 0 1 7 2 Z",
            "M12 18 H12.01"
        )
    }

    val Refresh: ImageVector by lazy {
        strokeIcon(
            "Refresh",
            2f,
            "M23 4 V10 H17",
            "M1 20 V14 H7",
            "M3.51 9 A9 9 0 0 1 18.36 5.64 L23 10",
            "M1 14 L5.64 18.36 A9 9 0 0 0 20.49 15"
        )
    }
}
