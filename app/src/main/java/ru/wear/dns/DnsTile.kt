package ru.wear.dns

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders.*
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.*
import androidx.wear.protolayout.LayoutElementBuilders.*
import androidx.wear.protolayout.ModifiersBuilders.*
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.StateBuilders.State
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.tiles.RequestBuilders.*
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.launch

class DnsTile : TileService() {
    private companion object {
        // The host may deliver one click twice while refreshing a tile.
        private var consumed: String? = null
        private var sequence = android.os.SystemClock.elapsedRealtimeNanos()
    }

    override fun onTileResourcesRequest(requestParams: ResourcesRequest): ListenableFuture<Resources> =
        CallbackToFutureAdapter.getFuture { it.set(Resources.Builder().setVersion("1").build()); "resources" }

    override fun onTileRequest(requestParams: TileRequest): ListenableFuture<Tile> =
        CallbackToFutureAdapter.getFuture { result ->
            val app = application as WearDns
            app.scope.launch {
                try {
                    app.refresh().join()
                    val s = app.state.value
                    val click = requestParams.currentState.lastClickableId
                    if (s.canChange() && ':' in click && click != consumed) {
                        consumed = click
                        val id = click.substringAfter(':')
                        if (id == "resume" && s.config.enabled && s.running && s.config.manual != null)
                            app.auto(true).join()
                        else s.config.profile(id)?.takeIf { it.star &&
                            (s.dns?.matches(it.dns) != true || (s.running && s.config.manual == null))
                        }?.let { app.select(it.dns).join() }
                    }
                    val device = requestParams.deviceConfiguration
                    val width = device.screenWidthDp.takeIf { it > 0 } ?: 192
                    val height = device.screenHeightDp.takeIf { it > 0 } ?: width
                    result.set(render(app.state.value, width.toFloat(), height.toFloat(), device.fontScale))
                } catch (e: Exception) { result.setException(e) }
            }
            "WearDNS"
        }

    private fun render(s: Ui, width: Float, screenHeight: Float, fontScale: Float): Tile {
        val c = s.config
        val ctx = localized(c.language)
        val column = Column.Builder().setHorizontalAlignment(HORIZONTAL_ALIGN_CENTER)
        val token = ++sequence
        val resume = s.canChange() && s.running && c.manual != null
        val count = if (screenHeight >= 220f) 3 else 2
        val favorites = c.favorites().take(if (resume) count - 1 else count)
        val active = c.current(s.dns)
        val status = when (s.status) {
            R.string.failed, R.string.timeout, R.string.unconfirmed, R.string.write_error,
            R.string.offline, R.string.checking -> ctx.getString(s.status)
            else -> null
        }
        fun line(label: String, id: String, page: String? = null, selected: Boolean = false, header: Boolean = false) {
            val click = Clickable.Builder()
            if (page == null) click.setId("$token:$id").setOnClick(LoadAction.Builder().build())
            else click.setId(id).setOnClick(LaunchAction.Builder().setAndroidActivity(AndroidActivity.Builder()
                .setPackageName(packageName).setClassName(MainActivity::class.java.name)
                .addKeyToExtraMapping("page",stringExtra(page)).build()).build())
            val height = if (header) 35f else minOf(48f, (screenHeight - 51f) / count - 3f)
            val color = if (selected) 0xff77e6ce else if (header) 0xff000000 else 0xff19272e
            val textColor = if (selected) 0xff062a25 else if (header) 0xff77e6ce else 0xffe6fff8
            val content = Text.Builder().setText(label).setMaxLines(if (header) 2 else 1)
                .setFontStyle(FontStyle.Builder().setSize(sp(if (header) 12f else 14f))
                    .setColor(argb(textColor.toInt())).build()).build()
            column.addContent(Box.Builder().setWidth(dp(width * if (header) .60f else .72f)).setHeight(dp(height))
                .setModifiers(Modifiers.Builder().setClickable(click.build()).setBackground(Background.Builder()
                    .setColor(argb(color.toInt())).setCorner(Corner.Builder().setRadius(dp(height/2)).build()).build()).build())
                .addContent(content).build())
            column.addContent(Spacer.Builder().setHeight(dp(3f)).build())
        }
        val head = status ?: active?.takeIf { it !in favorites }?.let(ctx::title)
            ?: ctx.routeName(s.route, compact = width * .60f < 104f * fontScale)
        line("$head\u00a0›","open",if (!s.canChange() || status != null) "info" else "profiles",header = true)
        if (!s.canChange()) line(ctx.getString(s.issue()),"access","info")
        else {
            if (favorites.isEmpty()) line(ctx.getString(R.string.favorites),"edit","favorites")
            for (p in favorites) line(ctx.title(p),p.id,selected = active?.id == p.id)
            if (resume) line(ctx.getString(R.string.resume_rules),"resume")
        }
        val root = Box.Builder().setWidth(expand()).setHeight(expand()).addContent(column.build()).build()
        return Tile.Builder().setResourcesVersion("1").setState(State.Builder().build())
            .setTileTimeline(Timeline.fromLayoutElement(root)).build()
    }
}
