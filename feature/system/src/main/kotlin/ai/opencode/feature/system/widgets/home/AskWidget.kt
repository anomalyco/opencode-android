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
 * A shortcut for sending a prompt: the field and send open Ask OpenCode, the mic starts a call, + opens a
 * new session, and each project chip opens a new session in that project.
 */
class AskWidget : HomeWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(ONE_ROW, MARKED, ONE_ROW_WIDE, TWO_ROWS, TWO_ROWS_WIDE, FULL, FULL_WIDE, FULL_WIDEST))

    @Composable
    override fun Content(data: HomeWidgetData) {
        val server = data.current
        val size = LocalSize.current
        when {
            server == null && size.height < FULL.height -> NotPairedRow(wide = size.width >= ONE_ROW_WIDE.width)
            server == null -> HomeWidgetNotPaired()
            size.width < ONE_ROW_WIDE.width -> Small(mark = size.width >= MARKED.width)
            size.height < TWO_ROWS.height -> OneRow()
            size.height < FULL.height -> TwoRows(data.currentServerKey, projects(server).firstOrNull().takeIf { size.width >= TWO_ROWS_WIDE.width })
            else -> Full(data.currentServerKey, projects(server), size.width)
        }
    }

    private companion object {
        val ONE_ROW = DpSize(110.dp, 40.dp)
        val MARKED = DpSize(140.dp, 40.dp)
        val ONE_ROW_WIDE = DpSize(250.dp, 40.dp)
        val TWO_ROWS = DpSize(250.dp, 88.dp)
        val TWO_ROWS_WIDE = DpSize(300.dp, 88.dp)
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
private fun controlAction(kind: String): Action = actionStartActivity(OpenCodeControls.intent(LocalContext.current, kind, null))

@Composable
private fun placeholderStyle(): TextStyle = HomeWidgetText.body(homeWidgetColors.secondaryText).copy(fontSize = 14.sp)

@Composable
private fun Mark() {
    Image(
        provider = ImageProvider(R.drawable.ic_opencode_mark),
        contentDescription = null,
        modifier = GlanceModifier.size(16.dp),
        colorFilter = ColorFilter.tint(homeWidgetColors.text),
    )
}

@Composable
private fun Icon(drawable: Int, color: ColorProvider) {
    Image(ImageProvider(drawable), contentDescription = null, modifier = GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(color))
}

/** A 48 dp tall target around an icon, filled when [fill] is set. */
@Composable
private fun IconButton(drawable: Int, description: String, onClick: Action, width: Dp = 48.dp, fill: Dp? = null, radius: Dp = 8.dp) {
    val colors = homeWidgetColors
    Box(
        modifier = GlanceModifier.width(width).height(48.dp).clickable(onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (fill == null) {
            Icon(drawable, colors.secondaryText)
        } else {
            HomeWidgetSurface(GlanceModifier.size(fill), fill = colors.primary, border = colors.primary, radius = radius) { Icon(drawable, colors.onPrimary) }
        }
    }
}

@Composable
private fun NewSessionButton() {
    IconButton(CoreR.drawable.ms_add, localized(R.string.system_new_session), controlAction(OpenCodeControlKind.NEW_SESSION))
}

@Composable
private fun MicButton() {
    IconButton(CoreR.drawable.ms_mic, localized(R.string.system_start_call), controlAction(OpenCodeControlKind.START_CALL), width = 40.dp)
}

@Composable
private fun SendButton() {
    IconButton(CoreR.drawable.ms_arrow_upward, localized(R.string.system_ask_title), askAction(), fill = 32.dp)
}

/** 2x1: the mark, the field and a filled mic. */
@Composable
private fun Small(mark: Boolean) {
    HomeWidgetCard(GlanceModifier.clickable(askAction())) {
        Row(modifier = GlanceModifier.fillMaxSize().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (mark) {
                Mark()
                Spacer(GlanceModifier.width(10.dp))
            }
            Text(localized(R.string.system_home_widget_ask_placeholder_short), GlanceModifier.defaultWeight(), placeholderStyle(), maxLines = 1)
            IconButton(
                CoreR.drawable.ms_mic, localized(R.string.system_start_call), controlAction(OpenCodeControlKind.START_CALL),
                fill = 40.dp, radius = 12.dp,
            )
        }
    }
}

/** 4x1 on a short row: everything on one line. */
@Composable
private fun OneRow() {
    HomeWidgetCard(GlanceModifier.clickable(askAction())) {
        Row(modifier = GlanceModifier.fillMaxSize().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Mark()
            Spacer(GlanceModifier.width(10.dp))
            Text(localized(R.string.system_home_widget_ask_placeholder), GlanceModifier.defaultWeight(), placeholderStyle(), maxLines = 1)
            NewSessionButton()
            MicButton()
            SendButton()
        }
    }
}

/** The field's text over its controls, as the desktop composer draws them. */
@Composable
private fun FieldContent(serverKey: String?, project: HomeWidgetData.Session?) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Text(
            localized(R.string.system_home_widget_ask_placeholder),
            GlanceModifier.fillMaxWidth().defaultWeight().padding(start = 16.dp, end = 16.dp, top = 11.dp),
            placeholderStyle(),
            maxLines = 1,
        )
        Row(modifier = GlanceModifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            NewSessionButton()
            Box(modifier = GlanceModifier.defaultWeight()) {
                if (project != null) ProjectChip(serverKey, project)
            }
            MicButton()
            SendButton()
        }
    }
}

/** 4x1: the whole widget is the field, with the newest project. */
@Composable
private fun TwoRows(serverKey: String?, project: HomeWidgetData.Session?) {
    HomeWidgetCard(GlanceModifier.clickable(askAction())) { FieldContent(serverKey, project) }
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
        Row(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Mark()
            Spacer(GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(localized(R.string.system_home_widget_pair), style = HomeWidgetText.title(), maxLines = 1)
                Text(localized(R.string.system_home_widget_not_paired), style = HomeWidgetText.caption(), maxLines = 1)
            }
        }
    }
}
