package app.clienty.vpn.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Hand-crafted architectural vector icon set for Clienty.
 * Built on a strict 24x24 grid with sharp square caps and miter joins.
 */
object ClientyIcons {
    private fun icon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        strokeWidth: Float = 1.75f,
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            pathBuilder = block
        )
    }

    private fun ImageVector.Builder.fillPath(
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = SolidColor(Color.Black),
            pathBuilder = block
        )
    }

    /** Architectural Clienty C-conduit glyph */
    val BrandMark: ImageVector by lazy {
        icon("BrandMark") {
            fillPath {
                moveTo(3f, 4f)
                lineTo(20f, 4f)
                lineTo(20f, 7f)
                lineTo(6.5f, 7f)
                lineTo(6.5f, 17f)
                lineTo(20f, 17f)
                lineTo(20f, 20f)
                lineTo(3f, 20f)
                close()
            }
            fillPath {
                moveTo(11f, 10.5f)
                lineTo(21f, 10.5f)
                lineTo(21f, 13.5f)
                lineTo(11f, 13.5f)
                close()
            }
        }
    }

    /** Tunnel breaker / power conduit */
    val TunnelSwitch: ImageVector by lazy {
        icon("TunnelSwitch") {
            strokePath(1.9f) {
                moveTo(12f, 3f)
                lineTo(12f, 11f)
            }
            strokePath(1.9f) {
                moveTo(7.5f, 5.5f)
                lineTo(4.5f, 5.5f)
                lineTo(4.5f, 20f)
                lineTo(19.5f, 20f)
                lineTo(19.5f, 5.5f)
                lineTo(16.5f, 5.5f)
            }
        }
    }

    /** Server nodes / stepped endpoint matrix */
    val Nodes: ImageVector by lazy {
        icon("Nodes") {
            strokePath {
                moveTo(3f, 4.5f)
                lineTo(21f, 4.5f)
                lineTo(21f, 9.5f)
                lineTo(3f, 9.5f)
                close()
                moveTo(3f, 14.5f)
                lineTo(21f, 14.5f)
                lineTo(21f, 19.5f)
                lineTo(3f, 19.5f)
                close()
                moveTo(6.5f, 7f)
                lineTo(8f, 7f)
                moveTo(6.5f, 17f)
                lineTo(8f, 17f)
                moveTo(13f, 7f)
                lineTo(17.5f, 7f)
                moveTo(13f, 17f)
                lineTo(17.5f, 17f)
            }
        }
    }

    /** Asymmetric packet fork / routing */
    val Routing: ImageVector by lazy {
        icon("Routing") {
            strokePath {
                moveTo(3f, 12f)
                lineTo(9.5f, 12f)
                lineTo(14.5f, 6f)
                lineTo(21f, 6f)
                moveTo(9.5f, 12f)
                lineTo(14.5f, 18f)
                lineTo(21f, 18f)
                moveTo(18.5f, 3.5f)
                lineTo(21f, 6f)
                lineTo(18.5f, 8.5f)
                moveTo(18.5f, 15.5f)
                lineTo(21f, 18f)
                lineTo(18.5f, 20.5f)
            }
        }
    }

    /** Precision sliders / configuration */
    val Settings: ImageVector by lazy {
        icon("Settings") {
            strokePath {
                moveTo(3f, 6f)
                lineTo(21f, 6f)
                moveTo(3f, 12f)
                lineTo(21f, 12f)
                moveTo(3f, 18f)
                lineTo(21f, 18f)
            }
            fillPath {
                moveTo(7f, 3.5f)
                lineTo(10f, 3.5f)
                lineTo(10f, 8.5f)
                lineTo(7f, 8.5f)
                close()
                moveTo(14.5f, 9.5f)
                lineTo(17.5f, 9.5f)
                lineTo(17.5f, 14.5f)
                lineTo(14.5f, 14.5f)
                close()
                moveTo(9f, 15.5f)
                lineTo(12f, 15.5f)
                lineTo(12f, 20.5f)
                lineTo(9f, 20.5f)
                close()
            }
        }
    }

    /** Terminal ledger / runtime journal */
    val Logs: ImageVector by lazy {
        icon("Logs") {
            strokePath {
                moveTo(3.5f, 4f)
                lineTo(20.5f, 4f)
                lineTo(20.5f, 20f)
                lineTo(3.5f, 20f)
                close()
                moveTo(7f, 9f)
                lineTo(10f, 11.5f)
                lineTo(7f, 14f)
                moveTo(12f, 14f)
                lineTo(17f, 14f)
            }
        }
    }

    /** Protocol packet frame */
    val Protocol: ImageVector by lazy {
        icon("Protocol") {
            strokePath {
                moveTo(12f, 2.5f)
                lineTo(20.5f, 7.2f)
                lineTo(20.5f, 16.8f)
                lineTo(12f, 21.5f)
                lineTo(3.5f, 16.8f)
                lineTo(3.5f, 7.2f)
                close()
                moveTo(3.5f, 7.2f)
                lineTo(12f, 12f)
                lineTo(20.5f, 7.2f)
                moveTo(12f, 12f)
                lineTo(12f, 21.5f)
            }
        }
    }

    /** Strict Kill-Switch padlock */
    val Lock: ImageVector by lazy {
        icon("Lock") {
            strokePath {
                moveTo(5f, 10.5f)
                lineTo(19f, 10.5f)
                lineTo(19f, 20.5f)
                lineTo(5f, 20.5f)
                close()
                moveTo(8f, 10.5f)
                lineTo(8f, 6.5f)
                lineTo(12f, 3.5f)
                lineTo(16f, 6.5f)
                lineTo(16f, 10.5f)
                moveTo(12f, 14f)
                lineTo(12f, 17f)
            }
        }
    }

    /** DNS lookup / resolver crosshair */
    val Dns: ImageVector by lazy {
        icon("Dns") {
            strokePath {
                moveTo(4f, 4f)
                lineTo(20f, 4f)
                lineTo(20f, 20f)
                lineTo(4f, 20f)
                close()
                moveTo(4f, 12f)
                lineTo(20f, 12f)
                moveTo(12f, 4f)
                lineTo(12f, 20f)
            }
            fillPath {
                moveTo(10f, 10f)
                lineTo(14f, 10f)
                lineTo(14f, 14f)
                lineTo(10f, 14f)
                close()
            }
        }
    }

    /** Installed apps grid for split-tunneling */
    val Apps: ImageVector by lazy {
        icon("Apps") {
            strokePath {
                moveTo(3.5f, 3.5f)
                lineTo(10f, 3.5f)
                lineTo(10f, 10f)
                lineTo(3.5f, 10f)
                close()
                moveTo(14f, 3.5f)
                lineTo(20.5f, 3.5f)
                lineTo(20.5f, 10f)
                lineTo(14f, 10f)
                close()
                moveTo(3.5f, 14f)
                lineTo(10f, 14f)
                lineTo(10f, 20.5f)
                lineTo(3.5f, 20.5f)
                close()
                moveTo(14f, 14f)
                lineTo(20.5f, 14f)
                lineTo(20.5f, 20.5f)
                lineTo(14f, 20.5f)
                close()
            }
        }
    }

    /** Latency / RTT step waveform */
    val Ping: ImageVector by lazy {
        icon("Ping") {
            strokePath {
                moveTo(2.5f, 14f)
                lineTo(7f, 14f)
                lineTo(9.5f, 5.5f)
                lineTo(13.5f, 18.5f)
                lineTo(16.5f, 10.5f)
                lineTo(18.5f, 14f)
                lineTo(21.5f, 14f)
            }
        }
    }

    /** Clipboard URI import */
    val Clipboard: ImageVector by lazy {
        icon("Clipboard") {
            strokePath {
                moveTo(8f, 3.5f)
                lineTo(16f, 3.5f)
                lineTo(16f, 6.5f)
                lineTo(8f, 6.5f)
                close()
                moveTo(16f, 5f)
                lineTo(19.5f, 5f)
                lineTo(19.5f, 20.5f)
                lineTo(4.5f, 20.5f)
                lineTo(4.5f, 5f)
                lineTo(8f, 5f)
                moveTo(8.5f, 11.5f)
                lineTo(15.5f, 11.5f)
                moveTo(8.5f, 15.5f)
                lineTo(13.5f, 15.5f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        icon("Plus") {
            strokePath {
                moveTo(12f, 4f)
                lineTo(12f, 20f)
                moveTo(4f, 12f)
                lineTo(20f, 12f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            strokePath {
                moveTo(4f, 6.5f)
                lineTo(20f, 6.5f)
                moveTo(9f, 3.5f)
                lineTo(15f, 3.5f)
                lineTo(15f, 6.5f)
                lineTo(9f, 6.5f)
                close()
                moveTo(6.5f, 6.5f)
                lineTo(7.5f, 20.5f)
                lineTo(16.5f, 20.5f)
                lineTo(17.5f, 6.5f)
                moveTo(10.5f, 10.5f)
                lineTo(10.5f, 16.5f)
                moveTo(13.5f, 10.5f)
                lineTo(13.5f, 16.5f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        icon("Edit") {
            strokePath {
                moveTo(4f, 20f)
                lineTo(4.5f, 15.5f)
                lineTo(16.5f, 3.5f)
                lineTo(20.5f, 7.5f)
                lineTo(8.5f, 19.5f)
                close()
                moveTo(14f, 6f)
                lineTo(18f, 10f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            strokePath(2f) {
                moveTo(4.5f, 12.5f)
                lineTo(9.5f, 17.5f)
                lineTo(19.5f, 6.5f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            strokePath {
                moveTo(5.5f, 5.5f)
                lineTo(18.5f, 18.5f)
                moveTo(18.5f, 5.5f)
                lineTo(5.5f, 18.5f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            strokePath {
                moveTo(9f, 5.5f)
                lineTo(15.5f, 12f)
                lineTo(9f, 18.5f)
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        icon("ArrowBack") {
            strokePath {
                moveTo(19.5f, 12f)
                lineTo(5f, 12f)
                moveTo(10.5f, 6.5f)
                lineTo(5f, 12f)
                lineTo(10.5f, 17.5f)
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            strokePath {
                moveTo(4f, 4f)
                lineTo(15.5f, 4f)
                lineTo(15.5f, 15.5f)
                lineTo(4f, 15.5f)
                close()
                moveTo(15.5f, 15.5f)
                lineTo(20.5f, 20.5f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        icon("Copy") {
            strokePath {
                moveTo(8.5f, 8.5f)
                lineTo(20f, 8.5f)
                lineTo(20f, 20f)
                lineTo(8.5f, 20f)
                close()
                moveTo(15.5f, 8.5f)
                lineTo(15.5f, 4f)
                lineTo(4f, 4f)
                lineTo(4f, 15.5f)
                lineTo(8.5f, 15.5f)
            }
        }
    }

    val Export: ImageVector by lazy {
        icon("Export") {
            strokePath {
                moveTo(12f, 15.5f)
                lineTo(12f, 4f)
                moveTo(7.5f, 8.5f)
                lineTo(12f, 4f)
                lineTo(16.5f, 8.5f)
                moveTo(4f, 15f)
                lineTo(4f, 20f)
                lineTo(20f, 20f)
                lineTo(20f, 15f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        icon("Folder") {
            strokePath {
                moveTo(3f, 5.5f)
                lineTo(9.5f, 5.5f)
                lineTo(11.5f, 8f)
                lineTo(21f, 8f)
                lineTo(21f, 19f)
                lineTo(3f, 19f)
                close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            strokePath {
                moveTo(19.5f, 9f)
                lineTo(19.5f, 4.5f)
                lineTo(15f, 4.5f)
                moveTo(19.5f, 4.5f)
                lineTo(15.5f, 8.5f)
                moveTo(4.5f, 12f)
                lineTo(4.5f, 5.5f)
                lineTo(11.5f, 5.5f)
                moveTo(19.5f, 12f)
                lineTo(19.5f, 18.5f)
                lineTo(12.5f, 18.5f)
            }
        }
    }

    val ExternalLink: ImageVector by lazy {
        icon("ExternalLink") {
            strokePath {
                moveTo(13.5f, 4.5f)
                lineTo(19.5f, 4.5f)
                lineTo(19.5f, 10.5f)
                moveTo(19.5f, 4.5f)
                lineTo(11f, 13f)
                moveTo(10f, 6.5f)
                lineTo(4.5f, 6.5f)
                lineTo(4.5f, 19.5f)
                lineTo(17.5f, 19.5f)
                lineTo(17.5f, 14f)
            }
        }
    }

    val BootStart: ImageVector by lazy {
        icon("BootStart") {
            strokePath {
                moveTo(12f, 3.5f)
                lineTo(12f, 14.5f)
                moveTo(7.5f, 8f)
                lineTo(12f, 3.5f)
                lineTo(16.5f, 8f)
                moveTo(5f, 19.5f)
                lineTo(19f, 19.5f)
            }
        }
    }

    val NetworkSwitch: ImageVector by lazy {
        icon("NetworkSwitch") {
            strokePath {
                moveTo(4f, 8f)
                lineTo(20f, 8f)
                moveTo(16f, 4.5f)
                lineTo(20f, 8f)
                lineTo(16f, 11.5f)
                moveTo(20f, 16f)
                lineTo(4f, 16f)
                moveTo(8f, 12.5f)
                lineTo(4f, 16f)
                lineTo(8f, 19.5f)
            }
        }
    }

    val CpuWake: ImageVector by lazy {
        icon("CpuWake") {
            strokePath {
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 6.5f)
                lineTo(17.5f, 17.5f)
                lineTo(6.5f, 17.5f)
                close()
                moveTo(10f, 3.5f)
                lineTo(10f, 6.5f)
                moveTo(14f, 3.5f)
                lineTo(14f, 6.5f)
                moveTo(10f, 17.5f)
                lineTo(10f, 20.5f)
                moveTo(14f, 17.5f)
                lineTo(14f, 20.5f)
                moveTo(3.5f, 10f)
                lineTo(6.5f, 10f)
                moveTo(3.5f, 14f)
                lineTo(6.5f, 14f)
                moveTo(17.5f, 10f)
                lineTo(20.5f, 10f)
                moveTo(17.5f, 14f)
                lineTo(20.5f, 14f)
            }
        }
    }

    val LanBypass: ImageVector by lazy {
        icon("LanBypass") {
            strokePath {
                moveTo(3.5f, 17f)
                lineTo(20.5f, 17f)
                moveTo(7f, 17f)
                lineTo(7f, 11.5f)
                moveTo(17f, 17f)
                lineTo(17f, 11.5f)
                moveTo(4f, 5f)
                lineTo(10f, 5f)
                lineTo(10f, 11.5f)
                lineTo(4f, 11.5f)
                close()
                moveTo(14f, 5f)
                lineTo(20f, 5f)
                lineTo(20f, 11.5f)
                lineTo(14f, 11.5f)
                close()
            }
        }
    }

    val TrafficNotif: ImageVector by lazy {
        icon("TrafficNotif") {
            strokePath {
                moveTo(4f, 5f)
                lineTo(20f, 5f)
                lineTo(20f, 17f)
                lineTo(9f, 17f)
                lineTo(5f, 20.5f)
                lineTo(5f, 17f)
                lineTo(4f, 17f)
                close()
                moveTo(8f, 9.5f)
                lineTo(16f, 9.5f)
                moveTo(8f, 13f)
                lineTo(13f, 13f)
            }
        }
    }

    val ProxyPort: ImageVector by lazy {
        icon("ProxyPort") {
            strokePath {
                moveTo(5f, 4.5f)
                lineTo(19f, 4.5f)
                lineTo(19f, 19.5f)
                lineTo(5f, 19.5f)
                close()
                moveTo(9f, 9f)
                lineTo(15f, 9f)
                lineTo(15f, 15f)
                lineTo(9f, 15f)
                close()
            }
        }
    }

    val MtuFrame: ImageVector by lazy {
        icon("MtuFrame") {
            strokePath {
                moveTo(3.5f, 7f)
                lineTo(20.5f, 7f)
                moveTo(3.5f, 17f)
                lineTo(20.5f, 17f)
                moveTo(6.5f, 4.5f)
                lineTo(3.5f, 7f)
                lineTo(6.5f, 9.5f)
                moveTo(17.5f, 14.5f)
                lineTo(20.5f, 17f)
                lineTo(17.5f, 19.5f)
                moveTo(12f, 10f)
                lineTo(12f, 14f)
            }
        }
    }

    val Ipv6Stack: ImageVector by lazy {
        icon("Ipv6Stack") {
            strokePath {
                moveTo(4f, 6f)
                lineTo(20f, 6f)
                moveTo(4f, 12f)
                lineTo(20f, 12f)
                moveTo(4f, 18f)
                lineTo(20f, 18f)
                moveTo(7f, 6f)
                lineTo(7f, 18f)
                moveTo(17f, 6f)
                lineTo(17f, 18f)
            }
        }
    }

    val TlsFragment: ImageVector by lazy {
        icon("TlsFragment") {
            strokePath {
                moveTo(3.5f, 6f)
                lineTo(10f, 6f)
                lineTo(10f, 18f)
                lineTo(3.5f, 18f)
                close()
                moveTo(14f, 6f)
                lineTo(20.5f, 6f)
                lineTo(20.5f, 18f)
                lineTo(14f, 18f)
                close()
                moveTo(12f, 3.5f)
                lineTo(12f, 20.5f)
            }
        }
    }

    val MuxStreams: ImageVector by lazy {
        icon("MuxStreams") {
            strokePath {
                moveTo(3.5f, 6f)
                lineTo(9f, 6f)
                lineTo(12f, 12f)
                lineTo(20.5f, 12f)
                moveTo(3.5f, 12f)
                lineTo(12f, 12f)
                moveTo(3.5f, 18f)
                lineTo(9f, 18f)
                lineTo(12f, 12f)
            }
        }
    }

    val FastOpen: ImageVector by lazy {
        icon("FastOpen") {
            strokePath {
                moveTo(13f, 3.5f)
                lineTo(6f, 13f)
                lineTo(12f, 13f)
                lineTo(11f, 20.5f)
                lineTo(18f, 11f)
                lineTo(12f, 11f)
                close()
            }
        }
    }

    val SniffInspect: ImageVector by lazy {
        icon("SniffInspect") {
            strokePath {
                moveTo(3.5f, 12f)
                lineTo(8f, 6.5f)
                lineTo(16f, 6.5f)
                lineTo(20.5f, 12f)
                lineTo(16f, 17.5f)
                lineTo(8f, 17.5f)
                close()
                moveTo(10f, 10f)
                lineTo(14f, 10f)
                lineTo(14f, 14f)
                lineTo(10f, 14f)
                close()
            }
        }
    }

    val TimerSync: ImageVector by lazy {
        icon("TimerSync") {
            strokePath {
                moveTo(5f, 5f)
                lineTo(19f, 5f)
                lineTo(19f, 19f)
                lineTo(5f, 19f)
                close()
                moveTo(12f, 8f)
                lineTo(12f, 12.5f)
                lineTo(15.5f, 14.5f)
            }
        }
    }

    val PaletteTheme: ImageVector by lazy {
        icon("PaletteTheme") {
            strokePath {
                moveTo(4f, 4f)
                lineTo(20f, 4f)
                lineTo(20f, 20f)
                lineTo(4f, 20f)
                close()
                moveTo(4f, 12f)
                lineTo(20f, 12f)
                moveTo(12f, 4f)
                lineTo(12f, 20f)
            }
        }
    }

    val SpeedUnitIcon: ImageVector by lazy {
        icon("SpeedUnitIcon") {
            strokePath {
                moveTo(4f, 17f)
                lineTo(4f, 9f)
                lineTo(9f, 5f)
                lineTo(15f, 5f)
                lineTo(20f, 9f)
                lineTo(20f, 17f)
                close()
                moveTo(12f, 13.5f)
                lineTo(16f, 9f)
            }
        }
    }

    val ListCompact: ImageVector by lazy {
        icon("ListCompact") {
            strokePath {
                moveTo(4f, 6.5f)
                lineTo(20f, 6.5f)
                moveTo(4f, 12f)
                lineTo(20f, 12f)
                moveTo(4f, 17.5f)
                lineTo(20f, 17.5f)
            }
        }
    }
}
