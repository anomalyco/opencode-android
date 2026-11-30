package ai.opencode.feature.system.widgets.home

import ai.opencode.core.R as CoreR
import ai.opencode.core.strings.localized
import ai.opencode.feature.system.R
import ai.opencode.feature.system.SystemAction
import ai.opencode.feature.system.intents.AskOpenCodeActivity
import ai.opencode.feature.system.intents.OpenCodeControlKind
import ai.opencode.feature.system.intents.SystemActionActivity
import ai.opencode.feature.system.widgets.OpenCodeControls
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

/**
 * A shortcut for sending a prompt, drawn as the composer at every size: the field and send open Ask OpenCode,
 * the mic starts a call, and each project chip opens a new session in that project.
 */
class AskWidget : HomeWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(ONE_ROW, ONE_ROW_ROOMY, ONE_ROW_WIDE, NARROW, NARROW_ROOMY, TWO_ROWS, TALL, TALL_ROOMY, FULL, FULL_WIDE, FULL_WIDEST),
    )

    @Composable
    override fun Content(data: HomeWidgetData) {
        val server = data.current
        val size = LocalSize.current
        val roomy = size.width >= ONE_ROW_ROOMY.width
        val wide = size.width >= ONE_ROW_WIDE.width
        when {
            server == null && size.height < FULL.height -> NotPairedRow(wide)
            server == null -> HomeWidgetNotPaired()
            size.height < TWO_ROWS.height -> OneRow(mic = roomy, short = !wide)
            wide && size.height >= FULL.height -> Full(data.currentServerKey, projects(server), size.width)
            else -> HomeWidgetCard(GlanceModifier.clickable(askAction())) {
                val projects = projects(server)
                val scale = LocalContext.current.resources.configuration.fontScale
                val lines = ((size.height.value - STACK_CHROME - 20f * scale) / 32f).toInt().coerceAtLeast(0)
                val stacked = if (wide) emptyList() else projects.take(lines)
                FieldContent(data.currentServerKey, projects.firstOrNull().takeIf { wide }, stacked, short = !roomy)
            }
        }
    }

    private companion object {
        val ONE_ROW = DpSize(110.dp, 40.dp)
        val ONE_ROW_ROOMY = DpSize(150.dp, 40.dp)
        val ONE_ROW_WIDE = DpSize(250.dp, 40.dp)
        val NARROW = DpSize(110.dp, 88.dp)
        val NARROW_ROOMY = DpSize(150.dp, 88.dp)
        val TWO_ROWS = DpSize(250.dp, 88.dp)
        val TALL = DpSize(110.dp, 180.dp)
        val TALL_ROOMY = DpSize(150.dp, 180.dp)
        val FULL = DpSize(250.dp, 180.dp)
        val FULL_WIDE = DpSize(300.dp, 180.dp)
        val FULL_WIDEST = DpSize(350.dp, 180.dp)
    }
}

class AskWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AskWidget()
}

/** One session per project, newest first. */
private fun projects(server: HomeWidgetData.Server): List<HomeWidgetData.Session> {
    val seen = mutableSetOf<String>()
    val result = mutableListOf<HomeWidgetData.Session>()
    for (session in server.sessions.sortedByDescending { it.updatedAt }) {
        val id = session.projectID ?: continue
        if (seen.add(id)) result += session
    }
    return result
}

@Composable
private fun askAction(): Action = actionStartActivity(Intent(LocalContext.current, AskOpenCodeActivity::class.java))

@Composable
private fun placeholderStyle(): TextStyle = HomeWidgetText.body(homeWidgetColors.secondaryText).copy(fontSize = 14.sp)

@Composable
private fun Icon(drawable: Int, color: ColorProvider) {
    Image(ImageProvider(drawable), contentDescription = null, modifier = GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(color))
}

/** A 48 dp tall target around an icon, filled when [fill] is set. */
@Composable
private fun IconButton(drawable: Int, description: String, onClick: Action, width: Dp = 48.dp, fill: Dp? = null) {
    val colors = homeWidgetColors
    Box(
        modifier = GlanceModifier.width(width).height(48.dp).clickable(onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (fill == null) {
            Icon(drawable, colors.secondaryText)
        } else {
            HomeWidgetSurface(GlanceModifier.size(fill), fill = colors.primary, border = colors.primary) { Icon(drawable, colors.onPrimary) }
        }
    }
}

@Composable
private fun MicButton() {
    val call = OpenCodeControls.intent(LocalContext.current, OpenCodeControlKind.START_CALL, null)
    IconButton(CoreR.drawable.ms_mic, localized(R.string.system_start_call), actionStartActivity(call), width = 40.dp)
}

@Composable
private fun SendButton() {
    IconButton(CoreR.drawable.ms_arrow_upward, localized(R.string.system_ask_title), askAction(), fill = 32.dp)
}

/** Too short for two lines: the field's text and its controls on one. */
@Composable
private fun OneRow(mic: Boolean, short: Boolean) {
    val placeholder = if (short) R.string.system_home_widget_ask_placeholder_short else R.string.system_home_widget_ask_placeholder
    HomeWidgetCard(GlanceModifier.clickable(askAction())) {
        Row(
            modifier = GlanceModifier.fillMaxSize().padding(start = if (mic) 16.dp else 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(localized(placeholder), GlanceModifier.defaultWeight(), placeholderStyle(), maxLines = 1)
            if (mic) MicButton()
            SendButton()
        }
    }
}

/** The field's text over its controls, as the desktop composer draws them, with [stacked] projects between. */
@Composable
private fun FieldContent(
    serverKey: String?,
    project: HomeWidgetData.Session?,
    stacked: List<HomeWidgetData.Session> = emptyList(),
    short: Boolean = false,
) {
    val placeholder = if (short) R.string.system_home_widget_ask_placeholder_short else R.string.system_home_widget_ask_placeholder
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Text(
            localized(placeholder),
            GlanceModifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 11.dp),
            placeholderStyle(),
            maxLines = 1,
        )
        Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight().padding(start = 12.dp, end = 12.dp, top = 4.dp)) {
            for (session in stacked) ProjectChip(serverKey, session)
        }
        Row(modifier = GlanceModifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = GlanceModifier.defaultWeight().padding(start = 12.dp)) {
                if (project != null) ProjectChip(serverKey, project)
            }
            MicButton()
            SendButton()
        }
    }
}

/** 4x2: the wordmark, the field, and as many of the newest projects as fit. */
@Composable
private fun Full(serverKey: String?, projects: List<HomeWidgetData.Session>, width: Dp) {
    HomeWidgetCard {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 13.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HomeWidgetWordmark(150.dp)
            Spacer(GlanceModifier.height(12.dp))
            HomeWidgetSurface(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight().clickable(askAction()),
                radius = 10.dp,
                contentAlignment = Alignment.TopStart,
            ) { FieldContent(serverKey, project = null) }
            if (projects.isNotEmpty()) {
                Spacer(GlanceModifier.height(13.dp))
                ChipRow(serverKey, projects, width - 26.dp)
            }
        }
    }
}

/** Chips sized to their names; the last one that fits only in part takes the rest of the row and ellipsizes. */
@Composable
private fun ChipRow(serverKey: String?, projects: List<HomeWidgetData.Session>, width: Dp) {
    val fontScale = LocalContext.current.resources.configuration.fontScale
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        var left = width.value
        for ((index, session) in projects.take(5).withIndex()) {
            val gap = if (index == 0) 0f else CHIP_GAP
            val chip = CHIP_INSET + session.projectName.orEmpty().length * CHAR_WIDTH * fontScale
            if (gap + CHIP_INSET + 4 * CHAR_WIDTH * fontScale > left) break
            if (gap > 0) Spacer(GlanceModifier.width(gap.dp))
            if (gap + chip > left) {
                Box(modifier = GlanceModifier.defaultWeight()) { ProjectChip(serverKey, session) }
                break
            }
            ProjectChip(serverKey, session)
            left -= gap + chip
        }
    }
}

@Composable
private fun ProjectChip(serverKey: String?, session: HomeWidgetData.Session) {
    val name = session.projectName.orEmpty()
    val action = SystemAction(serverKey, SystemAction.Destination.Draft(session.projectID))
    Row(
        modifier = GlanceModifier.height(32.dp).cornerRadius(6.dp)
            .clickable(actionStartActivity(SystemActionActivity.intent(LocalContext.current, action)))
            .padding(horizontal = 4.dp)
            .semantics { contentDescription = localized(R.string.system_home_widget_ask_new_session_in, name) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeWidgetProjectBadge(session, size = 16.dp)
        Spacer(GlanceModifier.width(6.dp))
        Text(name, style = HomeWidgetText.caption(), maxLines = 1)
    }
}

private const val CHIP_INSET = 30f
private const val CHIP_GAP = 12f
private const val CHAR_WIDTH = 6.2f
private const val STACK_CHROME = 63f

/** Not paired, too short for [HomeWidgetNotPaired]: the whole widget opens the app to pair. */
@Composable
private fun NotPairedRow(wide: Boolean) {
    val context = LocalContext.current
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return HomeWidgetCard {}
    val open = actionStartActivity(launch)
    HomeWidgetCard(GlanceModifier.clickable(open)) {
        if (!wide) {
            Box(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                Text(localized(R.string.system_home_widget_pair), style = HomeWidgetText.title().copy(textAlign = TextAlign.Center), maxLines = 2)
            }
            return@HomeWidgetCard
        }
        Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(localized(R.string.system_home_widget_pair), style = HomeWidgetText.title(), maxLines = 1)
            Text(localized(R.string.system_home_widget_not_paired), style = HomeWidgetText.caption(), maxLines = 1)
        }
    }
}
