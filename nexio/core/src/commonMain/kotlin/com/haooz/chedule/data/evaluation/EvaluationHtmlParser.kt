package com.haooz.chedule.data.evaluation

/**
 * 解析正方评教详情页的动态问卷。
 *
 * 正方不同学校会改变题目数量和题目分组，不能依赖固定的 12/16 项索引；这里按
 * `panel-pjdx`、`table[data-pjzbxm_id]`、`tr.tr-xspj` 和 radio 的 data 属性动态读取。
 */
object EvaluationHtmlParser {

    private val panelPattern = Regex(
        """<[^>]*\bclass\s*=\s*[\"'][^\"']*\bpanel-pjdx\b[^\"']*[\"'][^>]*>""",
        setOf(RegexOption.IGNORE_CASE),
    )
    private val tablePattern = Regex(
        """<table\b([^>]*)>(.*?)</table\s*>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val rowPattern = Regex(
        """<tr\b([^>]*)>(.*?)</tr\s*>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val tdPattern = Regex(
        """<td\b[^>]*>(.*?)</td\s*>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val labelPattern = Regex(
        """<label\b([^>]*)>(.*?)</label\s*>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val inputPattern = Regex(
        """<input\b([^>]*)>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val blockquotePattern = Regex(
        """<blockquote\b[^>]*>(.*?)</blockquote\s*>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    fun parse(html: String): EvaluationTemplate {
        val panel = panelPattern.find(html)
            ?: throw EvaluationProtocolException("教评详情页缺少 panel-pjdx")
        val panelStart = panel.range.first
        val nextPanelStart = panelPattern.find(html, panel.range.last + 1)?.range?.first ?: html.length
        val panelHtml = html.substring(panelStart, nextPanelStart)
        val panelAttrs = attributes(panel.value)
        val panelId = attr(panelAttrs, "data-pjmbmcb_id")
            ?: throw EvaluationProtocolException("教评详情页缺少 data-pjmbmcb_id")
        val formId = attr(panelAttrs, "data-xspfb_id")

        val sections = tablePattern.findAll(panelHtml)
            .mapNotNull { tableMatch ->
                val tableAttrs = attributes(tableMatch.groupValues[1])
                val sectionId = attr(tableAttrs, "data-pjzbxm_id") ?: return@mapNotNull null
                val title = titleBefore(panelHtml, tableMatch.range.first)
                val questions = parseQuestions(
                    tableHtml = tableMatch.groupValues[2],
                    sectionId = sectionId,
                )
                if (questions.isEmpty()) null else EvaluationSection(sectionId, title, questions)
            }
            .toList()

        if (sections.isEmpty()) {
            throw EvaluationProtocolException("教评详情页未解析出任何题目")
        }
        return EvaluationTemplate(panelId = panelId, formId = formId, sections = sections)
    }

    private fun parseQuestions(tableHtml: String, sectionId: String): List<EvaluationQuestion> =
        rowPattern.findAll(tableHtml).mapNotNull { rowMatch ->
            val rowAttrs = attributes(rowMatch.groupValues[1])
            if (!hasClass(rowAttrs["class"], "tr-xspj") && attr(rowAttrs, "data-pjzbxm_id") == null) {
                return@mapNotNull null
            }
            val rowHtml = rowMatch.groupValues[2]
            val questionId = attr(rowAttrs, "data-pjzbxm_id")
                ?: throw EvaluationProtocolException("教评题目缺少 data-pjzbxm_id")
            val text = tdPattern.find(rowHtml)?.groupValues?.get(1)?.let(::plainText).orEmpty()
            val inputs = inputPattern.findAll(rowHtml).toList()
            val options = parseOptions(rowHtml, inputs)
            if (options.isEmpty()) {
                throw EvaluationProtocolException("题目 $questionId 未解析出评分选项")
            }
            val firstAttrs = inputs.firstOrNull()?.let { attributes(it.groupValues[1]) }.orEmpty()
            EvaluationQuestion(
                id = questionId,
                text = text,
                sectionId = sectionId,
                rubricBankId = firstAttrs.firstValue(rowAttrs, "data-pfdjdmb_id"),
                scoreGroupId = firstAttrs.firstValue(rowAttrs, "data-zsmbmcb_id"),
                options = options,
            )
        }.toList()

    private fun parseOptions(rowHtml: String, inputs: List<MatchResult>): List<EvaluationOption> {
        val labels = labelPattern.findAll(rowHtml).toList()
        return inputs.mapNotNull { input ->
            val inputAttrs = attributes(input.groupValues[1])
            val optionId = attr(inputAttrs, "data-pfdjdmxmb_id")
                ?: attr(inputAttrs, "value")
                ?: return@mapNotNull null
            val label = labels.firstOrNull { it.value.contains(input.value) }
                ?.groupValues?.get(2)?.let(::plainText)
                ?.takeIf { it.isNotBlank() }
                ?: optionId
            EvaluationOption(optionId, label)
        }.distinctBy { it.id }
    }

    private fun titleBefore(panelHtml: String, position: Int): String {
        val prefix = panelHtml.substring(0, position)
        return blockquotePattern.findAll(prefix).lastOrNull()
            ?.groupValues?.get(1)?.let(::plainText).orEmpty()
    }

    private fun attributes(source: String): Map<String, String> =
        ATTRIBUTE_PATTERN.findAll(source).associate { match ->
            match.groupValues[1].lowercase() to decodeEntities(match.groupValues[2])
        }

    private fun attr(attrs: Map<String, String>, name: String): String? =
        attrs[name.lowercase()]?.takeIf { it.isNotBlank() }

    private fun Map<String, String>.firstValue(
        fallback: Map<String, String>,
        name: String,
    ): String? = attr(this, name) ?: attr(fallback, name)

    private fun hasClass(value: String?, expected: String): Boolean =
        value.orEmpty().split(Regex("\\s+")).any { it.equals(expected, ignoreCase = true) }

    private fun plainText(html: String): String =
        decodeEntities(TAG_PATTERN.replace(html, ""))
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun decodeEntities(text: String): String {
        var result = text
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&#39;", "'", ignoreCase = true)
        result = NUMERIC_ENTITY_PATTERN.replace(result) { match ->
            val raw = match.groupValues[1]
            val code = if (raw.startsWith("x", ignoreCase = true)) {
                raw.substring(1).toIntOrNull(16)
            } else {
                raw.toIntOrNull()
            }
            code?.toChar()?.toString() ?: match.value
        }
        return result
    }

    private val ATTRIBUTE_PATTERN = Regex(
        """([:\w-]+)\s*=\s*[\"']([^\"']*)[\"']""",
        RegexOption.IGNORE_CASE,
    )
    private val TAG_PATTERN = Regex("<[^>]+>")
    private val NUMERIC_ENTITY_PATTERN = Regex("&#([xX]?[0-9a-fA-F]+);")
}
