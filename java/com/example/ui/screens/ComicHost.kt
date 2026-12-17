package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import com.example.data.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import com.example.curriculum.Curriculum
import com.example.model.McqQuestion
import com.example.model.StudyClass
import com.example.model.StudyGroup

class ComicUi(
    val badge: (subjectId: String, chapterId: String) -> (() -> Unit)?,
    val entry: @Composable () -> Unit,
)

val LocalComicUi = staticCompositionLocalOf<ComicUi?> { null }

/** Wraps the Practice tab: supplies the comic badges, the viewer and the admin manager. */
@Composable
fun ComicHost(
    activeClass: StudyClass,
    activeGroup: StudyGroup,
    questions: List<McqQuestion>,
    userId: String,
    isGuest: Boolean,
    isAdmin: Boolean,
    onPractice: (subjectId: String, chapterIds: Set<String>) -> Unit,
    content: @Composable () -> Unit,
) {
    if (isGuest) {
        val hint = ComicUi(badge = { _, _ -> null }, entry = { Text("📚 কমিকস দেখতে Google দিয়ে সাইন-ইন করুন") })
        CompositionLocalProvider(LocalComicUi provides hint) { content() }
        return
    }
    val context = LocalContext.current
    val repo = remember { ComicRepository(context.applicationContext) }
    val comics by remember { repo.comics() }.collectAsState(emptyMap())
    val links by remember { repo.links() }.collectAsState(emptyMap())
    var open by remember { mutableStateOf<Triple<Comic, String, Set<String>>?>(null) }
    var showAdmin by remember { mutableStateOf(false) }
    var showTopics by remember { mutableStateOf(false) }

    fun find(t: ComicTarget) = comics[links[t.scope] ?: t.shared]?.takeIf { it.pdfUrl.startsWith("https://") }
    // Classes with a chapter curriculum use chapters as topics; SSC / BCS use the question topics.
    val hasChapters = Curriculum.trackFor(activeClass.id) != null

    val ui = ComicUi(
        badge = { subjectId, chapterId ->
            Curriculum.chapter(chapterId)?.let { chapter ->
                find(comicTarget(activeClass.id, subjectId, chapterId, chapter.name))?.let { comic ->
                    { open = Triple(comic, subjectId, setOf(chapterId)) }
                }
            }
        },
        entry = {
            Column {
                OutlinedButton({ showTopics = true }, Modifier.fillMaxWidth()) { Text("📚 কমিকস") }
                if (isAdmin) TextButton({ showAdmin = true }) { Text("⚙ Comic Link Manager") }
            }
        },
    )
    CompositionLocalProvider(LocalComicUi provides ui) { content() }

    if (showTopics) {
        val rows = remember(questions, activeClass, activeGroup) {
            QuestionBank.subjectsFor(activeClass, activeGroup).flatMap { s ->
                QuestionBank.questionsForSubject(s.id, activeClass, activeGroup, questions)
                    .map { it.topic }.filter { it.isNotBlank() }.distinct().map { s to it }
            }
        }
        val chapterReady = Curriculum.trackFor(activeClass.id)?.subjectIds.orEmpty().mapNotNull { Curriculum.subject(it) }.flatMap { s ->
            val appId = Curriculum.appSubjectId(s.id)
            s.parts.flatMap { it.chapters }.mapNotNull { ch ->
                find(comicTarget(activeClass.id, appId, ch.id, ch.name))?.let { Triple(appId, ch, it) }
            }
        }
        val ready = if (hasChapters) emptyList() else rows.mapNotNull { (s, topic) -> find(comicTarget(activeClass.id, s.id, null, topic))?.let { Triple(s, topic, it) } }
        AlertDialog(
            onDismissRequest = { showTopics = false },
            confirmButton = { TextButton({ showTopics = false }) { Text("বন্ধ") } },
            title = { Text("টপিক কমিক") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (ready.isEmpty() && chapterReady.isEmpty()) Text("শীঘ্রই আসছে (Coming Soon)")
                    chapterReady.forEach { (appId, ch, comic) ->
                        TextButton({ open = Triple(comic, appId, setOf(ch.id)) }) { Text("📖 ${ch.name}") }
                    }
                    ready.forEach { (s, topic, comic) ->
                        TextButton({ open = Triple(comic, s.id, emptySet()) }) { Text("📖 ${s.name} · $topic") }
                    }
                }
            },
        )
    }
    if (showAdmin) ComicAdmin(repo, questions, comics, links) { showAdmin = false }
    open?.let { (comic, subjectId, chapters) ->
        ComicViewer(
            comic = comic,
            onClaimXp = { repo.claimXp(userId, comic.id) },
            onPractice = { open = null; showTopics = false; onPractice(subjectId, chapters) },
            onClose = { open = null },
        )
    }
}

@Composable
private fun <T> Picker(label: String, options: List<T>, selected: T?, name: (T) -> String, onPick: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ expanded = true }, Modifier.fillMaxWidth()) { Text("$label: ${selected?.let(name) ?: "—"}") }
        DropdownMenu(expanded, { expanded = false }) {
            options.forEach { o -> DropdownMenuItem({ Text(name(o)) }, { expanded = false; onPick(o) }) }
        }
    }
}

@Composable
private fun ComicAdmin(
    repo: ComicRepository,
    questions: List<McqQuestion>,
    comics: Map<String, Comic>,
    links: Map<String, String>,
    onClose: () -> Unit,
) {
    var cls by remember { mutableStateOf(StudyClass.HSC) }
    val subjects = remember(cls) { StudyGroup.entries.flatMap { QuestionBank.subjectsFor(cls, it) }.distinctBy { it.id } }
    var subjectId by remember(cls) { mutableStateOf(subjects.firstOrNull()?.id.orEmpty()) }
    // (chapter id or null, name)
    val topics = remember(cls, subjectId, questions) {
        val curriculum = if (Curriculum.trackFor(cls.id) != null) Curriculum.subjectForApp(subjectId) else null
        curriculum?.parts?.flatMap { p -> p.chapters.map { it.id to it.name } }
            ?: StudyGroup.entries.flatMap { QuestionBank.questionsForSubject(subjectId, cls, it, questions) }
                .map { it.topic }.filter { it.isNotBlank() }.distinct().map { (null as String?) to it }
    }
    var topic by remember(cls, subjectId) { mutableStateOf<Pair<String?, String>?>(null) }
    val target = topic?.let { comicTarget(cls.id, subjectId, it.first, it.second) }
    val currentId = target?.let { links[it.scope] ?: it.shared }
    val current = currentId?.let { comics[it] }

    var shared by remember(target, currentId) { mutableStateOf(currentId?.startsWith("only__") != true) }
    var sharedId by remember(target, currentId) { mutableStateOf(currentId?.takeUnless { it.startsWith("only__") } ?: target?.shared.orEmpty()) }
    var url by remember(target, current?.pdfUrl) { mutableStateOf(current?.pdfUrl.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember(target) { mutableStateOf("") }
    var confirmDelete by remember(target) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun run(done: String, action: suspend () -> Unit) {
        busy = true
        status = ""
        scope.launch {
            status = try { action(); done } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "❌ ${e.message}" }
            busy = false
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(8.dp)) {
                TextButton(onClose) { Text("← Comic Link Manager") }
                Picker("Class", StudyClass.entries.toList(), cls, { it.label }) { cls = it }
                Picker("Subject", subjects, subjects.firstOrNull { it.id == subjectId }, { it.name }) { subjectId = it.id }
                Picker("Topic", topics, topic, { (if (comics[comicTarget(cls.id, subjectId, it.first, it.second).let { t -> links[t.scope] ?: t.shared }] != null) "✅ " else "") + it.second }) { topic = it }
                if (target != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(shared, { shared = true }); Text("Shared")
                        RadioButton(!shared, { shared = false }); Text("Only this class / topic")
                    }
                    if (shared) OutlinedTextField(sharedId, { sharedId = it }, Modifier.fillMaxWidth(), label = { Text("Shared comicId") })
                    OutlinedTextField(url, { url = it.trim() }, Modifier.fillMaxWidth(), label = { Text("PDF URL (https)") })
                    val id = if (shared) sharedId.trim() else "only__${target.scope}"
                    val valid = url.startsWith("https://") && url.length <= 500 && id.isNotEmpty() && '/' !in id && !(shared && id.startsWith("only__"))
                    Button({ run("✅ সেভ হয়েছে") { repo.save(target, id, target.title, url) } }, enabled = valid && !busy) { Text("Save") }
                    if (current != null) TextButton({
                        if (confirmDelete) run("✅ মুছে ফেলা হয়েছে") { repo.delete(current.id) }
                        confirmDelete = !confirmDelete
                    }, enabled = !busy) { Text(if (confirmDelete) "নিশ্চিত? সব লিংকড টপিক থেকে মুছবে" else "Delete comic") }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(status)
            }
        }
    }
}
