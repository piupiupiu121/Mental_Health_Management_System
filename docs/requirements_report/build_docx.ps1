$ErrorActionPreference = "Stop"
$base = $PSScriptRoot
$htmlPath = Join-Path $base "report.html"
$docxPath = Join-Path $base "需求分析报告_基于SpringBoot的人机协同心理疏导系统.docx"
$pdfPath = Join-Path $base "需求分析报告_基于SpringBoot的人机协同心理疏导系统.pdf"

if (-not (Test-Path -LiteralPath $htmlPath)) { throw "HTML source not found: $htmlPath" }

$word = New-Object -ComObject Word.Application
$word.Visible = $false
$word.DisplayAlerts = 0
$doc = $null
try {
    $doc = $word.Documents.Open($htmlPath, $false, $false)

    $doc.PageSetup.PaperSize = 7
    $doc.PageSetup.TopMargin = $word.CentimetersToPoints(2.5)
    $doc.PageSetup.BottomMargin = $word.CentimetersToPoints(2.5)
    $doc.PageSetup.LeftMargin = $word.CentimetersToPoints(3.0)
    $doc.PageSetup.RightMargin = $word.CentimetersToPoints(2.5)
    $doc.PageSetup.HeaderDistance = $word.CentimetersToPoints(1.5)
    $doc.PageSetup.FooterDistance = $word.CentimetersToPoints(1.5)

    $normal = $doc.Styles.Item(-1)
    $normal.Font.Name = "Times New Roman"
    $normal.Font.NameAscii = "Times New Roman"
    $normal.Font.NameFarEast = "宋体"
    $normal.Font.Size = 14
    $normal.ParagraphFormat.LineSpacingRule = 1
    $normal.ParagraphFormat.FirstLineIndent = 28
    $normal.ParagraphFormat.SpaceBefore = 0
    $normal.ParagraphFormat.SpaceAfter = 0

    $headingIds = @(-2, -3, -4)
    foreach ($id in $headingIds) {
        $style = $doc.Styles.Item($id)
        $style.Font.Name = "Times New Roman"
        $style.Font.NameAscii = "Times New Roman"
        $style.Font.NameFarEast = "宋体"
        $style.Font.Size = 14
        $style.Font.Bold = 0
        $style.ParagraphFormat.LineSpacingRule = 1
        $style.ParagraphFormat.FirstLineIndent = 0
        $style.ParagraphFormat.LeftIndent = 0
        $style.ParagraphFormat.SpaceBefore = 6
        $style.ParagraphFormat.SpaceAfter = 0
        $style.ParagraphFormat.Alignment = 0
    }

    $titleStyle = $doc.Styles.Item(-63)
    $titleStyle.Font.Name = "Times New Roman"
    $titleStyle.Font.NameAscii = "Times New Roman"
    $titleStyle.Font.NameFarEast = "宋体"
    $titleStyle.Font.Size = 22
    $titleStyle.Font.Bold = -1
    $titleStyle.ParagraphFormat.Alignment = 1
    $titleStyle.ParagraphFormat.FirstLineIndent = 0
    $titleStyle.ParagraphFormat.LineSpacingRule = 1

    $tocRange = $doc.Content
    $tocFind = $tocRange.Find
    $tocFind.ClearFormatting()
    $tocFind.Text = "[[TOC]]"
    if ($tocFind.Execute()) {
        $tocRange.Text = ""
        $tocRange.Collapse(1)
        $toc = $doc.TablesOfContents.Add($tocRange, $true, 1, 3)
        $toc.Update()
    }

    foreach ($p in $doc.Paragraphs) {
        $text = $p.Range.Text.Trim()
        if ($text -match '^(图|表)\d+-\d+') {
            $p.Range.Font.Name = "Times New Roman"
            $p.Range.Font.NameAscii = "Times New Roman"
            $p.Range.Font.NameFarEast = "宋体"
            $p.Range.Font.Size = 10.5
            $p.Range.ParagraphFormat.FirstLineIndent = 0
            $p.Range.ParagraphFormat.Alignment = 1
            $p.Range.ParagraphFormat.LineSpacingRule = 0
            $p.Range.ParagraphFormat.SpaceBefore = 3
            $p.Range.ParagraphFormat.SpaceAfter = 3
        }
        elseif ($text -match '^\[\d+\]') {
            $p.Range.Font.Name = "Times New Roman"
            $p.Range.Font.NameAscii = "Times New Roman"
            $p.Range.Font.NameFarEast = "宋体"
            $p.Range.Font.Size = 10.5
            $p.Range.ParagraphFormat.FirstLineIndent = -21
            $p.Range.ParagraphFormat.LeftIndent = 21
            $p.Range.ParagraphFormat.LineSpacingRule = 0
            $p.Range.ParagraphFormat.SpaceBefore = 0
            $p.Range.ParagraphFormat.SpaceAfter = 0
        }
    }

    foreach ($table in $doc.Tables) {
        $table.Borders.Enable = $true
        foreach ($cell in $table.Range.Cells) {
            $cell.Range.Font.Name = "Times New Roman"
            $cell.Range.Font.NameAscii = "Times New Roman"
            $cell.Range.Font.NameFarEast = "宋体"
            $cell.Range.Font.Size = 10.5
            $cell.Range.ParagraphFormat.FirstLineIndent = 0
            $cell.Range.ParagraphFormat.LineSpacingRule = 0
            $cell.Range.ParagraphFormat.SpaceBefore = 0
            $cell.Range.ParagraphFormat.SpaceAfter = 0
        }
    }

    $section = $doc.Sections.Item(1)
    $doc.PageSetup.DifferentFirstPageHeaderFooter = -1
    $footer = $section.Footers.Item(1).Range
    $footer.Text = ""
    $footer.ParagraphFormat.Alignment = 1
    $footer.Fields.Add($footer, -1, "PAGE") | Out-Null

    $doc.Fields.Update()
    foreach ($toc in $doc.TablesOfContents) { $toc.Update() }

    if (Test-Path -LiteralPath $docxPath) { Remove-Item -LiteralPath $docxPath -Force }
    $doc.SaveAs2($docxPath, 16)
    if (Test-Path -LiteralPath $pdfPath) { Remove-Item -LiteralPath $pdfPath -Force }
    $doc.ExportAsFixedFormat($pdfPath, 17)

    $pages = $doc.ComputeStatistics(2)
    $words = $doc.ComputeStatistics(0)
    Write-Output "DOCX=$docxPath"
    Write-Output "PDF=$pdfPath"
    Write-Output "PAGES=$pages"
    Write-Output "WORDS=$words"
}
finally {
    if ($doc -ne $null) {
        try { $doc.Close($false) } catch {}
        [System.Runtime.InteropServices.Marshal]::ReleaseComObject($doc) | Out-Null
    }
    try { $word.Quit() } catch {}
    [System.Runtime.InteropServices.Marshal]::ReleaseComObject($word) | Out-Null
    [GC]::Collect()
    [GC]::WaitForPendingFinalizers()
}