package com.wxn.reader.presentation.bookReader.components

enum class TemplateCategory(val label: String) {
    BCOM_ACCOUNTS("B.Com Accounts (ગુજરાતી & English)"),
    WRITING_STUDY("Writing & Study"),
}

data class StudioTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: TemplateCategory,
    val html: String,
    val markdownFallback: String,
)

object StudioTemplates {

    val balanceSheet = StudioTemplate(
        id = "balance_sheet",
        title = "Balance Sheet (પાકું સરવૈયું)",
        subtitle = "4-column horizontal format with subheadings & double-underlined કુલ total",
        category = TemplateCategory.BCOM_ACCOUNTS,
        html = """
            <p class="table-caption"><strong>પાકું સરવૈયું (Balance Sheet)</strong></p>
            <p class="table-subcaption">તા. ___ / ___ / 20___ ના રોજનું</p>
            <table class="studio-table balance-sheet"><thead><tr><th>મૂડી-દેવા (Liabilities)</th><th class="num center-divider">રકમ (₹)</th><th>મિલકત-લેણાં (Assets)</th><th class="num">રકમ (₹)</th></tr></thead><tbody><tr class="subheading-row"><td><strong>મૂડી અને અનામત</strong></td><td class="num center-divider"></td><td><strong>કાયમી મિલકતો</strong></td><td class="num"></td></tr><tr><td>મૂડી</td><td class="num center-divider">0</td><td>જમીન અને મકાન</td><td class="num">0</td></tr><tr><td>સામાન્ય અનામત</td><td class="num center-divider">0</td><td>યંત્રો / ફર્નિચર</td><td class="num">0</td></tr><tr class="subheading-row"><td><strong>લાંબા ગાળાના દેવા</strong></td><td class="num center-divider"></td><td><strong>ચાલુ મિલકતો</strong></td><td class="num"></td></tr><tr><td>બેંક લોન</td><td class="num center-divider">0</td><td>આખર સ્ટોક</td><td class="num">0</td></tr><tr class="subheading-row"><td><strong>ચાલુ દેવા</strong></td><td class="num center-divider"></td><td>દેવાદારો</td><td class="num">0</td></tr><tr><td>લેણદારો</td><td class="num center-divider">0</td><td>રોકડ / બેંક સિલક</td><td class="num">0</td></tr><tr class="total-row"><td><strong>કુલ (Total)</strong></td><td class="num center-divider"><strong>0</strong></td><td><strong>કુલ (Total)</strong></td><td class="num"><strong>0</strong></td></tr></tbody></table>
        """.trimIndent(),
        markdownFallback = """
            **પાકું સરવૈયું (Balance Sheet)** — તા. ___ / ___ / 20___ ના રોજનું

            | મૂડી-દેવા (Liabilities) | રકમ (₹) | મિલકત-લેણાં (Assets) | રકમ (₹) |
            | --- | ---: | --- | ---: |
            | **મૂડી અને અનામત** | | **કાયમી મિલકતો** | |
            | મૂડી | 0 | જમીન અને મકાન | 0 |
            | સામાન્ય અનામત | 0 | યંત્રો / ફર્નિચર | 0 |
            | **ચાલુ દેવા** | | **ચાલુ મિલકતો** | |
            | લેણદારો | 0 | આખર સ્ટોક | 0 |
            | બેંક લોન | 0 | દેવાદારો / રોકડ | 0 |
            | **કુલ (Total)** | **0** | **કુલ (Total)** | **0** |
        """.trimIndent(),
    )

    val journalEntry = StudioTemplate(
        id = "journal_entry",
        title = "Journal Entry (આમનોંધ)",
        subtitle = "5-column grid (ક્રમ | વિગત | ખા.પા. | ઉધાર | જમા) with બાબતજે narration",
        category = TemplateCategory.BCOM_ACCOUNTS,
        html = """
            <p class="table-caption"><strong>આમનોંધ (Journal Entries)</strong></p>
            <table class="studio-table journal-table"><thead><tr><th>ક્રમ</th><th>વિગત (Particulars)</th><th>ખા.પા.</th><th class="num">ઉધાર (₹)</th><th class="num">જમા (₹)</th></tr></thead><tbody><tr><td>1</td><td>રોકડ ખાતે ... ઉધાર<br>&nbsp;&nbsp;&nbsp;&nbsp;તે મૂડી ખાતે જમા</td><td></td><td class="num">0</td><td class="num"><br>0</td></tr><tr class="narration-row"><td></td><td colspan="4"><em>બાબતજે: ______________________________________ તેના.</em></td></tr><tr><td>2</td><td>________ ખાતે ... ઉધાર<br>&nbsp;&nbsp;&nbsp;&nbsp;તે ________ ખાતે જમા</td><td></td><td class="num">0</td><td class="num"><br>0</td></tr><tr class="narration-row"><td></td><td colspan="4"><em>બાબતજે: ______________________________________ તેના.</em></td></tr><tr class="total-row"><td></td><td><strong>કુલ સરવાળો</strong></td><td></td><td class="num"><strong>0</strong></td><td class="num"><strong>0</strong></td></tr></tbody></table>
        """.trimIndent(),
        markdownFallback = """
            **આમનોંધ (Journal Entries)**

            | ક્રમ | વિગત (Particulars) | ખા.પા. | ઉધાર (₹) | જમા (₹) |
            | --- | --- | --- | ---: | ---: |
            | 1 | રોકડ ખાતે ... ઉધાર / તે મૂડી ખાતે | | 0 | 0 |
            | | *બાબતજે: ____________ તેના.* | | | |
            | 2 | ________ ખાતે ... ઉધાર / તે ________ ખાતે | | 0 | 0 |
            | | *બાબતજે: ____________ તેના.* | | | |
            | | **કુલ સરવાળો** | | **0** | **0** |
        """.trimIndent(),
    )

    val tAccountLedger = StudioTemplate(
        id = "t_account_ledger",
        title = "T-Account Ledger (ખાતું)",
        subtitle = "ઉ. / ખાતાનું નામ / જ. two-sided ledger with double centre divider",
        category = TemplateCategory.BCOM_ACCOUNTS,
        html = """
            <table class="studio-table ledger-table"><thead><tr><th style="text-align: left;">ઉ. (Dr.)</th><th colspan="4" style="text-align: center;">________________ ખાતું</th><th style="text-align: right;">જ. (Cr.)</th></tr><tr><th>તારીખ</th><th>વિગત</th><th class="num center-divider">રકમ (₹)</th><th>તારીખ</th><th>વિગત</th><th class="num">રકમ (₹)</th></tr></thead><tbody><tr><td>___</td><td>બા.આ.લા.</td><td class="num center-divider">0</td><td>___</td><td>બા.આ.લા.</td><td class="num">0</td></tr><tr><td>___</td><td>તે ________ ખાતે</td><td class="num center-divider">0</td><td>___</td><td>________ ખાતે</td><td class="num">0</td></tr><tr><td>___</td><td></td><td class="num center-divider"></td><td>___</td><td>બા.આ.લ.</td><td class="num">0</td></tr><tr class="total-row"><td></td><td><strong>કુલ</strong></td><td class="num center-divider"><strong>0</strong></td><td></td><td><strong>કુલ</strong></td><td class="num"><strong>0</strong></td></tr></tbody></table>
        """.trimIndent(),
        markdownFallback = """
            **ઉ. (Dr.) — ________ ખાતું — જ. (Cr.)**

            | તારીખ | વિગત | રકમ (₹) | તારીખ | વિગત | રકમ (₹) |
            | --- | --- | ---: | --- | --- | ---: |
            | ___ | બા.આ.લા. | 0 | ___ | બા.આ.લા. | 0 |
            | ___ | તે ________ ખાતે | 0 | ___ | ________ ખાતે | 0 |
            | ___ | | | ___ | બા.આ.લ. | 0 |
            | | **કુલ** | **0** | | **કુલ** | **0** |
        """.trimIndent(),
    )

    val tradingPlAccount = StudioTemplate(
        id = "trading_pl_account",
        title = "Trading & P&L Account (વેપાર અને નફા-નુકસાન ખાતું)",
        subtitle = "Two-sided statement with કાચો નફો & ચોખ્ખો નફો summary rows",
        category = TemplateCategory.BCOM_ACCOUNTS,
        html = """
            <p class="table-caption"><strong>વેપાર અને નફા-નુકસાન ખાતું (Trading &amp; P&amp;L A/c)</strong></p>
            <p class="table-subcaption">તા. ___ / ___ / 20___ ના રોજ પૂરા થતા વર્ષનું</p>
            <table class="studio-table trading-pl-table"><thead><tr><th>ઉ. (Dr.) વિગત</th><th class="num center-divider">રકમ (₹)</th><th>જ. (Cr.) વિગત</th><th class="num">રકમ (₹)</th></tr></thead><tbody><tr class="subheading-row"><td><strong>વેપાર ખાતું (Trading A/c)</strong></td><td class="num center-divider"></td><td><strong>વેચાણ અને આખર સ્ટોક</strong></td><td class="num"></td></tr><tr><td>શરૂઆતનો સ્ટોક</td><td class="num center-divider">0</td><td>વેચાણ (ચોખ્ખું)</td><td class="num">0</td></tr><tr><td>ખરીદી (ચોખ્ખી)</td><td class="num center-divider">0</td><td>આખર સ્ટોક</td><td class="num">0</td></tr><tr><td>પ્રત્યક્ષ ખર્ચા / મજૂરી</td><td class="num center-divider">0</td><td></td><td class="num"></td></tr><tr class="subheading-row"><td><strong>કાચો નફો (ન.નુ. ખાતે લઈ ગયા)</strong></td><td class="num center-divider"><strong>0</strong></td><td></td><td class="num"></td></tr><tr class="total-row"><td><strong>કુલ (વેપાર ખાતું)</strong></td><td class="num center-divider"><strong>0</strong></td><td><strong>કુલ (વેપાર ખાતું)</strong></td><td class="num"><strong>0</strong></td></tr><tr class="subheading-row"><td><strong>નફા-નુકસાન ખાતું (P&amp;L A/c)</strong></td><td class="num center-divider"></td><td><strong>કાચો નફો (વેપાર ખાતેથી લાવ્યા)</strong></td><td class="num"><strong>0</strong></td></tr><tr><td>વહીવટી ખર્ચા</td><td class="num center-divider">0</td><td>મળેલ વ્યાજ / કમિશન</td><td class="num">0</td></tr><tr><td>વેચાણ અને વિતરણ ખર્ચા</td><td class="num center-divider">0</td><td>અન્ય આવક</td><td class="num">0</td></tr><tr><td>ઘસારો / નાણાકીય ખર્ચા</td><td class="num center-divider">0</td><td></td><td class="num"></td></tr><tr class="subheading-row"><td><strong>ચોખ્ખો નફો (મૂડી ખાતે લઈ ગયા)</strong></td><td class="num center-divider"><strong>0</strong></td><td></td><td class="num"></td></tr><tr class="total-row"><td><strong>કુલ (નફા-નુકસાન ખાતું)</strong></td><td class="num center-divider"><strong>0</strong></td><td><strong>કુલ (નફા-નુકસાન ખાતું)</strong></td><td class="num"><strong>0</strong></td></tr></tbody></table>
        """.trimIndent(),
        markdownFallback = """
            **વેપાર અને નફા-નુકસાન ખાતું (Trading & P&L A/c)**

            | ઉ. (Dr.) વિગત | રકમ (₹) | જ. (Cr.) વિગત | રકમ (₹) |
            | --- | ---: | --- | ---: |
            | શરૂઆતનો સ્ટોક | 0 | વેચાણ (ચોખ્ખું) | 0 |
            | ખરીદી (ચોખ્ખી) | 0 | આખર સ્ટોક | 0 |
            | **કાચો નફો** | **0** | | |
            | **કુલ (વેપાર)** | **0** | **કુલ (વેપાર)** | **0** |
            | વહીવટી / વેચાણ ખર્ચા | 0 | કાચો નફો (લાવ્યા) | 0 |
            | **ચોખ્ખો નફો** | **0** | અન્ય આવક | 0 |
            | **કુલ (ન.નુ.)** | **0** | **કુલ (ન.નુ.)** | **0** |
        """.trimIndent(),
    )

    val differenceTable = StudioTemplate(
        id = "difference_table",
        title = "Difference / Comparison Table (તફાવત)",
        subtitle = "Classic B.Com exam 3-column layout (મુદ્દા | પક્ષ A | પક્ષ B)",
        category = TemplateCategory.BCOM_ACCOUNTS,
        html = """
            <p class="table-caption"><strong>તફાવત: પક્ષ A અને પક્ષ B વચ્ચે</strong></p>
            <table class="studio-table comparison-table"><thead><tr><th>મુદ્દા (Point)</th><th>પક્ષ A</th><th>પક્ષ B</th></tr></thead><tbody><tr><td>1. અર્થ (Meaning)</td><td></td><td></td></tr><tr><td>2. ઉદ્દેશ (Objective)</td><td></td><td></td></tr><tr><td>3. સમયગાળો (Period)</td><td></td><td></td></tr><tr><td>4. અસર (Effect)</td><td></td><td></td></tr><tr><td>5. ઉદાહરણ (Example)</td><td></td><td></td></tr></tbody></table>
        """.trimIndent(),
        markdownFallback = """
            **તફાવત: પક્ષ A અને પક્ષ B વચ્ચે**

            | મુદ્દા (Point) | પક્ષ A | પક્ષ B |
            | --- | --- | --- |
            | 1. અર્થ (Meaning) | | |
            | 2. ઉદ્દેશ (Objective) | | |
            | 3. સમયગાળો (Period) | | |
            | 4. અસર (Effect) | | |
            | 5. ઉદાહરણ (Example) | | |
        """.trimIndent(),
    )

    val novelChapterDraft = StudioTemplate(
        id = "novel_chapter_draft",
        title = "Novel Chapter Draft",
        subtitle = "Chapter heading, dialogue spacing, scene break & italic author note",
        category = TemplateCategory.WRITING_STUDY,
        html = """
            <h1>Chapter X: Title</h1>
            <p>Set the scene in one vivid paragraph. Establish where the character stands, what has shifted, and the tension in the air.</p>
            <p>&ldquo;First line of dialogue goes here,&rdquo; she said quietly.</p>
            <p>&ldquo;And the answer that changes everything,&rdquo; he replied.</p>
            <hr class="scene-break">
            <p>Begin the next scene with a clear shift in time, place, or mood.</p>
            <blockquote class="author-note"><em>Author Note:</em> Jot down pacing reminders, continuity details, or ideas for the next draft here.</blockquote>
        """.trimIndent(),
        markdownFallback = """
            # Chapter X: Title

            Set the scene in one vivid paragraph. Establish where the character stands, what has shifted, and the tension in the air.

            "First line of dialogue goes here," she said quietly.

            "And the answer that changes everything," he replied.

            ---

            Begin the next scene with a clear shift in time, place, or mood.

            > *Author Note:* Jot down pacing reminders, continuity details, or ideas for the next draft here.
        """.trimIndent(),
    )

    val studyNotesFormula = StudioTemplate(
        id = "study_notes_formula",
        title = "Study Notes & Formula Sheet",
        subtitle = "Topic heading, key terms table, formula callout box & revision checklist",
        category = TemplateCategory.WRITING_STUDY,
        html = """
            <h2>Topic Title — Unit X</h2>
            <p><strong>Overview:</strong> Write a crisp 2-line summary of the core concept.</p>
            <table class="studio-table"><thead><tr><th>Key Term</th><th>Definition / Meaning</th></tr></thead><tbody><tr><td>Term 1</td><td>Clear one-line definition</td></tr><tr><td>Term 2</td><td>Clear one-line definition</td></tr><tr><td>Term 3</td><td>Clear one-line definition</td></tr></tbody></table>
            <blockquote class="formula-box"><strong>Formula / Key Rule:</strong><br>Result = (Input A + Input B) &divide; Base &times; 100</blockquote>
            <h3>Revision Checklist</h3>
            <ul><li>Understand core definitions &amp; assumptions</li><li>Practice 3 numerical / exam questions</li><li>Review exceptions and special cases</li></ul>
        """.trimIndent(),
        markdownFallback = """
            ## Topic Title — Unit X

            **Overview:** Write a crisp 2-line summary of the core concept.

            | Key Term | Definition / Meaning |
            | --- | --- |
            | Term 1 | Clear one-line definition |
            | Term 2 | Clear one-line definition |
            | Term 3 | Clear one-line definition |

            > **Formula / Key Rule:** Result = (Input A + Input B) ÷ Base × 100

            ### Revision Checklist

            - Understand core definitions & assumptions
            - Practice 3 numerical / exam questions
            - Review exceptions and special cases
        """.trimIndent(),
    )

    val all: List<StudioTemplate> = listOf(
        balanceSheet,
        journalEntry,
        tAccountLedger,
        tradingPlAccount,
        differenceTable,
        novelChapterDraft,
        studyNotesFormula,
    )

    fun byCategory(category: TemplateCategory): List<StudioTemplate> =
        all.filter { it.category == category }
}
