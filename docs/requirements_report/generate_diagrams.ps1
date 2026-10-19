Add-Type -AssemblyName System.Drawing

$ErrorActionPreference = "Stop"
$OutDir = Join-Path $PSScriptRoot "assets"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$FontTitle = [System.Drawing.Font]::new("Microsoft YaHei", 28, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$FontNode = [System.Drawing.Font]::new("Microsoft YaHei", 18, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
$FontNodeSmall = [System.Drawing.Font]::new("Microsoft YaHei", 15, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
$FontActor = [System.Drawing.Font]::new("Microsoft YaHei", 20, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)

function New-Figure([string]$Path, [int]$Width, [int]$Height, [string]$Title, [scriptblock]$Draw) {
    $bmp = [System.Drawing.Bitmap]::new($Width, $Height)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    try {
        $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
        $g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::ClearTypeGridFit
        $g.Clear([System.Drawing.Color]::White)
        $titleRect = [System.Drawing.RectangleF]::new(40, 24, $Width - 80, 55)
        $sf = [System.Drawing.StringFormat]::new()
        $sf.Alignment = [System.Drawing.StringAlignment]::Center
        $sf.LineAlignment = [System.Drawing.StringAlignment]::Center
        $g.DrawString($Title, $FontTitle, [System.Drawing.Brushes]::Black, $titleRect, $sf)
        $sf.Dispose()
        & $Draw $g
        $bmp.Save($Path, [System.Drawing.Imaging.ImageFormat]::Png)
    }
    finally {
        $g.Dispose()
        $bmp.Dispose()
    }
}

function New-Brush([System.Drawing.Color]$Color) { return [System.Drawing.SolidBrush]::new($Color) }
function New-Pen([System.Drawing.Color]$Color, [float]$Width = 2) { return [System.Drawing.Pen]::new($Color, $Width) }

function Draw-RoundedRect($g, [float]$x, [float]$y, [float]$w, [float]$h, [string]$Text, [System.Drawing.Color]$FillColor, [System.Drawing.Color]$BorderColor, [System.Drawing.Color]$TextColor, $Font, [float]$Radius = 16) {
    $rect = [System.Drawing.RectangleF]::new($x, $y, $w, $h)
    $path = [System.Drawing.Drawing2D.GraphicsPath]::new()
    try {
        $d = [Math]::Min($Radius * 2, [Math]::Min($w, $h))
        $path.AddArc($x, $y, $d, $d, 180, 90)
        $path.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
        $path.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
        $path.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
        $path.CloseFigure()
        $fill = New-Brush $FillColor
        $pen = New-Pen $BorderColor 2
        try {
            $g.FillPath($fill, $path)
            $g.DrawPath($pen, $path)
        }
        finally { $fill.Dispose(); $pen.Dispose() }
        $sf = [System.Drawing.StringFormat]::new()
        $sf.Alignment = [System.Drawing.StringAlignment]::Center
        $sf.LineAlignment = [System.Drawing.StringAlignment]::Center
        $sf.Trimming = [System.Drawing.StringTrimming]::EllipsisCharacter
        $textBrush = New-Brush $TextColor
        try { $g.DrawString($Text, $Font, $textBrush, [System.Drawing.RectangleF]::new($x + 8, $y + 4, $w - 16, $h - 8), $sf) }
        finally { $textBrush.Dispose(); $sf.Dispose() }
    }
    finally { $path.Dispose() }
}

function Draw-EllipseText($g, [float]$x, [float]$y, [float]$w, [float]$h, [string]$Text, $Font) {
    $fill = New-Brush ([System.Drawing.Color]::FromArgb(239, 247, 255))
    $border = New-Pen ([System.Drawing.Color]::FromArgb(71, 118, 170)) 2
    try {
        $g.FillEllipse($fill, $x, $y, $w, $h)
        $g.DrawEllipse($border, $x, $y, $w, $h)
    }
    finally { $fill.Dispose(); $border.Dispose() }
    $sf = [System.Drawing.StringFormat]::new()
    $sf.Alignment = [System.Drawing.StringAlignment]::Center
    $sf.LineAlignment = [System.Drawing.StringAlignment]::Center
    $textBrush = New-Brush ([System.Drawing.Color]::FromArgb(30, 48, 68))
    try { $g.DrawString($Text, $Font, $textBrush, [System.Drawing.RectangleF]::new($x + 14, $y + 5, $w - 28, $h - 10), $sf) }
    finally { $textBrush.Dispose(); $sf.Dispose() }
}

function Draw-Diamond($g, [float]$x, [float]$y, [float]$w, [float]$h, [string]$Text, $Font) {
    $cx = $x + $w / 2
    $cy = $y + $h / 2
    $pts = [System.Drawing.PointF[]]@(
        [System.Drawing.PointF]::new($cx, $y),
        [System.Drawing.PointF]::new($x + $w, $cy),
        [System.Drawing.PointF]::new($cx, $y + $h),
        [System.Drawing.PointF]::new($x, $cy)
    )
    $fill = New-Brush ([System.Drawing.Color]::FromArgb(255, 247, 224))
    $pen = New-Pen ([System.Drawing.Color]::FromArgb(177, 124, 40)) 2
    try { $g.FillPolygon($fill, $pts); $g.DrawPolygon($pen, $pts) }
    finally { $fill.Dispose(); $pen.Dispose() }
    $sf = [System.Drawing.StringFormat]::new()
    $sf.Alignment = [System.Drawing.StringAlignment]::Center
    $sf.LineAlignment = [System.Drawing.StringAlignment]::Center
    $textBrush = New-Brush ([System.Drawing.Color]::FromArgb(88, 57, 12))
    try { $g.DrawString($Text, $Font, $textBrush, [System.Drawing.RectangleF]::new($x + 28, $y + 22, $w - 56, $h - 44), $sf) }
    finally { $textBrush.Dispose(); $sf.Dispose() }
}

function Draw-Arrow($g, [System.Drawing.PointF]$From, [System.Drawing.PointF]$To, [System.Drawing.Color]$Color, [string]$Label = "") {
    $pen = New-Pen $Color 2
    $cap = [System.Drawing.Drawing2D.AdjustableArrowCap]::new(7, 8, $true)
    try {
        $pen.CustomEndCap = $cap
        $g.DrawLine($pen, $From, $To)
    }
    finally { $cap.Dispose(); $pen.Dispose() }
    if ($Label -ne "") {
        $brush = New-Brush ([System.Drawing.Color]::FromArgb(168, 45, 45))
        $font = [System.Drawing.Font]::new("Microsoft YaHei", 14, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
        try { $g.DrawString($Label, $font, $brush, ($From.X + $To.X) / 2 + 6, ($From.Y + $To.Y) / 2 - 24) }
        finally { $font.Dispose(); $brush.Dispose() }
    }
}

function Draw-Actor($g, [float]$cx, [float]$cy, [string]$Name) {
    $pen = New-Pen ([System.Drawing.Color]::FromArgb(38, 66, 96)) 3
    $fill = New-Brush ([System.Drawing.Color]::White)
    try {
        $g.FillEllipse($fill, $cx - 22, $cy - 78, 44, 44)
        $g.DrawEllipse($pen, $cx - 22, $cy - 78, 44, 44)
        $g.DrawLine($pen, $cx, $cy - 34, $cx, $cy + 30)
        $g.DrawLine($pen, $cx - 52, $cy - 5, $cx + 52, $cy - 5)
        $g.DrawLine($pen, $cx, $cy + 30, $cx - 38, $cy + 86)
        $g.DrawLine($pen, $cx, $cy + 30, $cx + 38, $cy + 86)
    }
    finally { $pen.Dispose(); $fill.Dispose() }
    $sf = [System.Drawing.StringFormat]::new()
    $sf.Alignment = [System.Drawing.StringAlignment]::Center
    $textBrush = New-Brush ([System.Drawing.Color]::FromArgb(24, 48, 72))
    try { $g.DrawString($Name, $FontActor, $textBrush, [System.Drawing.RectangleF]::new($cx - 90, $cy + 92, 180, 45), $sf) }
    finally { $textBrush.Dispose(); $sf.Dispose() }
}

function Draw-UseCaseFigure([string]$FileName, [string]$Title, [string]$ActorName, [string[]]$UseCases) {
    $path = Join-Path $OutDir $FileName
    New-Figure $path 1400 1000 $Title {
        param($g)
        $boundaryPen = New-Pen ([System.Drawing.Color]::FromArgb(91, 123, 153)) 2
        try { $g.DrawRectangle($boundaryPen, 360, 130, 950, 790) } finally { $boundaryPen.Dispose() }
        $boundaryFont = [System.Drawing.Font]::new("Microsoft YaHei", 20, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
        $boundaryBrush = New-Brush ([System.Drawing.Color]::FromArgb(55, 94, 128))
        try { $g.DrawString("心理疏导系统", $boundaryFont, $boundaryBrush, 705, 145) } finally { $boundaryFont.Dispose(); $boundaryBrush.Dispose() }
        Draw-Actor $g 130 500 $ActorName
        $linePen = New-Pen ([System.Drawing.Color]::FromArgb(170, 185, 198)) 2
        try {
            $count = $UseCases.Count
            for ($i = 0; $i -lt $count; $i++) {
                $col = $i % 2
                $row = [Math]::Floor($i / 2)
                $x = if ($col -eq 0) { 520 } else { 940 }
                $y = 220 + $row * 145
                $g.DrawLine($linePen, 210, 535, $x, $y + 42)
                Draw-EllipseText $g $x $y 330 84 $UseCases[$i] $FontNodeSmall
            }
        }
        finally { $linePen.Dispose() }
    }
}

function Draw-FunctionTree([string]$FileName, [string]$Title) {
    $path = Join-Path $OutDir $FileName
    New-Figure $path 1500 1120 $Title {
        param($g)
        $rootFill = [System.Drawing.Color]::FromArgb(228, 240, 255)
        $moduleFill = [System.Drawing.Color]::FromArgb(235, 249, 241)
        $leafFill = [System.Drawing.Color]::FromArgb(250, 250, 250)
        $border = [System.Drawing.Color]::FromArgb(78, 119, 152)
        $text = [System.Drawing.Color]::FromArgb(30, 49, 64)
        Draw-RoundedRect $g 70 455 250 120 "心理疏导系统" $rootFill $border $text $FontNode 18
        $modules = @(
            @("账号与权限管理", "注册登录；验证码；JWT鉴权；个人资料；数据导出与注销"),
            @("心理测评管理", "PHQ-9/GAD-7量表；在线答题；自动评分；结果解读；历史记录"),
            @("情绪记录与趋势分析", "每日打卡；情绪强度；标签与日记；周月趋势；统一时间轴"),
            @("AI对话与危机预警", "多轮对话；流式回复；RAG知识增强；风险词识别；预警记录"),
            @("人工跟进与在线沟通", "接警；脱敏会话；在线沟通；跟进回访；转介升级；案例反馈"),
            @("后台配置与运营管理", "用户与疏导师管理；题库；知识库；报表；系统配置；审计日志")
        )
        $linePen = New-Pen ([System.Drawing.Color]::FromArgb(128, 145, 160)) 2
        try {
            for ($i = 0; $i -lt $modules.Count; $i++) {
                $y = 55 + $i * 175
                $mx = 410; $mw = 300; $mh = 90
                $lx = 800; $lw = 620; $lh = 90
                $g.DrawLine($linePen, 320, 515, 365, 515)
                $g.DrawLine($linePen, 365, 100 + $i * 175, 365, 515)
                $g.DrawLine($linePen, 365, 100 + $i * 175, $mx, 100 + $i * 175)
                $g.DrawLine($linePen, $mx + $mw, 100 + $i * 175, $lx, 100 + $i * 175)
                Draw-RoundedRect $g $mx (100 + $i * 175 - $mh / 2) $mw $mh $modules[$i][0] $moduleFill $border $text $FontNode 14
                Draw-RoundedRect $g $lx (100 + $i * 175 - $lh / 2) $lw $lh $modules[$i][1] $leafFill $border $text $FontNodeSmall 12
            }
        }
        finally { $linePen.Dispose() }
    }
}

function Get-NodePoint($node, [string]$Side) {
    $cx = $node.X + $node.W / 2
    $cy = $node.Y + $node.H / 2
    switch ($Side) {
        "left" { return [System.Drawing.PointF]::new($node.X, $cy) }
        "right" { return [System.Drawing.PointF]::new($node.X + $node.W, $cy) }
        "top" { return [System.Drawing.PointF]::new($cx, $node.Y) }
        "bottom" { return [System.Drawing.PointF]::new($cx, $node.Y + $node.H) }
        default { return [System.Drawing.PointF]::new($cx, $cy) }
    }
}

function Draw-SnakeFlow([string]$FileName, [string]$Title, [object[]]$Steps, [int]$DecisionIndex = -1) {
    $path = Join-Path $OutDir $FileName
    New-Figure $path 1400 980 $Title {
        param($g)
        $positions = @()
        $cols = 4
        $xs = @(55, 390, 725, 1060)
        $ys = @(145, 430, 715)
        $w = 245; $h = 82
        for ($i = 0; $i -lt $Steps.Count; $i++) {
            $row = [Math]::Floor($i / $cols)
            $posInRow = $i % $cols
            $col = if ($row % 2 -eq 0) { $posInRow } else { $cols - 1 - $posInRow }
            $positions += [pscustomobject]@{ X = [float]$xs[$col]; Y = [float]$ys[$row]; W = [float]$w; H = [float]$h }
        }
        $edgePen = New-Pen ([System.Drawing.Color]::FromArgb(80, 103, 122)) 2
        try {
            for ($i = 1; $i -lt $positions.Count; $i++) {
                $a = $positions[$i - 1]
                $b = $positions[$i]
                $rowA = [Math]::Floor(($i - 1) / $cols)
                $rowB = [Math]::Floor($i / $cols)
                if ($rowA -eq $rowB) {
                    if ($rowA % 2 -eq 0) { $from = Get-NodePoint $a "right"; $to = Get-NodePoint $b "left" }
                    else { $from = Get-NodePoint $a "left"; $to = Get-NodePoint $b "right" }
                }
                else { $from = Get-NodePoint $a "bottom"; $to = Get-NodePoint $b "top" }
                $label = if (($i - 1) -eq $DecisionIndex) { "是" } else { "" }
                Draw-Arrow $g $from $to ([System.Drawing.Color]::FromArgb(80, 103, 122)) $label
            }
        }
        finally { $edgePen.Dispose() }
        $fillProcess = [System.Drawing.Color]::FromArgb(238, 245, 252)
        $fillStart = [System.Drawing.Color]::FromArgb(226, 245, 232)
        $fillEnd = [System.Drawing.Color]::FromArgb(247, 232, 232)
        $border = [System.Drawing.Color]::FromArgb(73, 108, 139)
        $text = [System.Drawing.Color]::FromArgb(29, 45, 58)
        for ($i = 0; $i -lt $Steps.Count; $i++) {
            $n = $positions[$i]
            $kind = if ($Steps[$i].Kind) { $Steps[$i].Kind } else { "process" }
            if ($kind -eq "decision") {
                Draw-Diamond $g ($n.X - 15) ($n.Y - 30) ($n.W + 30) ($n.H + 60) $Steps[$i].Text $FontNodeSmall
                $warnBrush = New-Brush ([System.Drawing.Color]::FromArgb(180, 55, 55))
                $warnFont = [System.Drawing.Font]::new("Microsoft YaHei", 13, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
                try { $g.DrawString("否：返回上一步处理", $warnFont, $warnBrush, $n.X + 20, $n.Y + $n.H + 38) }
                finally { $warnFont.Dispose(); $warnBrush.Dispose() }
            }
            else {
                $useFill = if ($kind -eq "start") { $fillStart } elseif ($kind -eq "end") { $fillEnd } else { $fillProcess }
                Draw-RoundedRect $g $n.X $n.Y $n.W $n.H $Steps[$i].Text $useFill $border $text $FontNodeSmall 14
            }
        }
    }
}

$visitorCases = @(
    "注册登录与匿名模式", "个人资料与隐私设置", "心理测评与历史查看", "情绪打卡与趋势分析",
    "AI对话疏导", "历史记录统一查看", "与疏导师在线沟通", "案例反馈与数据导出"
)
$counselorCases = @(
    "查看预警工作台", "接警并查看脱敏会话", "与来访者在线沟通", "填写跟进记录",
    "安排回访与结案", "转介医院或热线", "案例标注反馈", "查看个人工作统计"
)
$adminCases = @(
    "用户与疏导师管理", "预警监管与指派", "测评题库维护", "知识库维护与RAG同步",
    "报表查看与导出", "系统配置管理", "操作日志审计", "账号状态与权限管理"
)

Draw-UseCaseFigure "fig3-1_visitor_usecase.png" "图3-1 来访者用例图" "来访者" $visitorCases
Draw-UseCaseFigure "fig3-2_counselor_usecase.png" "图3-2 心理疏导师用例图" "心理疏导师" $counselorCases
Draw-UseCaseFigure "fig3-3_admin_usecase.png" "图3-3 数据管理员用例图" "数据管理员" $adminCases
Draw-FunctionTree "fig4-1_function_structure.png" "图4-1 系统整体功能结构图"

$flow1 = @(
    @{Text="开始"; Kind="start"},
    @{Text="进入登录或注册页面"; Kind="process"},
    @{Text="注册时校验邮箱验证码"; Kind="process"},
    @{Text="登录时校验图形验证码"; Kind="process"},
    @{Text="账号密码与账号状态是否正常？"; Kind="decision"},
    @{Text="签发JWT并识别角色"; Kind="process"},
    @{Text="进入对应角色首页"; Kind="process"},
    @{Text="记录登录与异常状态"; Kind="process"},
    @{Text="结束"; Kind="end"}
)
$flow2 = @(
    @{Text="开始"; Kind="start"},
    @{Text="选择PHQ-9或GAD-7量表"; Kind="process"},
    @{Text="加载量表题目"; Kind="process"},
    @{Text="提交全部答案"; Kind="process"},
    @{Text="累加选项分值"; Kind="process"},
    @{Text="分数是否落入风险区间？"; Kind="decision"},
    @{Text="生成对应等级与解读"; Kind="process"},
    @{Text="保存测评记录"; Kind="process"},
    @{Text="展示结果与历史"; Kind="process"},
    @{Text="结束"; Kind="end"}
)
$flow3 = @(
    @{Text="开始"; Kind="start"},
    @{Text="打开今日情绪打卡"; Kind="process"},
    @{Text="选择情绪类型和强度"; Kind="process"},
    @{Text="填写标签或日记"; Kind="process"},
    @{Text="是否已选择情绪？"; Kind="decision"},
    @{Text="按用户和日期新增或更新"; Kind="process"},
    @{Text="统计周月趋势和标签"; Kind="process"},
    @{Text="刷新首页图表"; Kind="process"},
    @{Text="结束"; Kind="end"}
)
$flow4 = @(
    @{Text="开始"; Kind="start"},
    @{Text="来访者发送对话消息"; Kind="process"},
    @{Text="AES加密并保存消息"; Kind="process"},
    @{Text="分析关键词与上下文"; Kind="process"},
    @{Text="是否命中风险线索？"; Kind="decision"},
    @{Text="创建或更新预警记录"; Kind="process"},
    @{Text="检索Chroma知识库"; Kind="process"},
    @{Text="构造提示词并流式生成回复"; Kind="process"},
    @{Text="保存回复并展示"; Kind="process"},
    @{Text="结束"; Kind="end"}
)
$flow5 = @(
    @{Text="开始"; Kind="start"},
    @{Text="疏导师接警"; Kind="process"},
    @{Text="查看脱敏会话"; Kind="process"},
    @{Text="与来访者在线沟通"; Kind="process"},
    @{Text="填写跟进记录"; Kind="process"},
    @{Text="是否需要转介升级？"; Kind="decision"},
    @{Text="推送医院或热线资源"; Kind="process"},
    @{Text="完成回访或结案"; Kind="process"},
    @{Text="更新预警状态"; Kind="process"},
    @{Text="结束"; Kind="end"}
)
$flow6 = @(
    @{Text="开始"; Kind="start"},
    @{Text="数据管理员登录后台"; Kind="process"},
    @{Text="编辑知识、题库或配置"; Kind="process"},
    @{Text="审核内容与权限"; Kind="process"},
    @{Text="审核是否通过？"; Kind="decision"},
    @{Text="保存并记录操作日志"; Kind="process"},
    @{Text="同步知识到向量库"; Kind="process"},
    @{Text="检查同步与运营结果"; Kind="process"},
    @{Text="结束"; Kind="end"}
)

Draw-SnakeFlow "fig4-2_account_flow.png" "图4-2 账号与权限管理流程图" $flow1 4
Draw-SnakeFlow "fig4-3_assessment_flow.png" "图4-3 心理测评流程图" $flow2 5
Draw-SnakeFlow "fig4-4_emotion_flow.png" "图4-4 情绪记录与趋势分析流程图" $flow3 4
Draw-SnakeFlow "fig4-5_ai_alert_flow.png" "图4-5 AI对话与危机预警流程图" $flow4 4
Draw-SnakeFlow "fig4-6_followup_flow.png" "图4-6 人工跟进与在线沟通流程图" $flow5 4
Draw-SnakeFlow "fig4-7_admin_flow.png" "图4-7 后台管理与知识库维护流程图" $flow6 4

$FontTitle.Dispose(); $FontNode.Dispose(); $FontNodeSmall.Dispose(); $FontActor.Dispose()
Write-Output "diagrams generated: $((Get-ChildItem $OutDir -Filter 'fig*.png').Count)"
