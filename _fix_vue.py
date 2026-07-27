# -*- coding: utf-8 -*-
import re

path = "D:/Mental_Health_Management_System/mindbridge-web/src/views/user/TrendsView.vue"
with open(path, "r", encoding="utf-8") as f:
    content = f.read()

print("Read:", len(content))

# 1. Broken closing tags
content = content.replace("</h3>h3>", "</h3>")
print("1. Done")

# 2. Extra closing spans
content = content.replace("\u60c5\u611f\u6253\u5361</span>    </span>", "\u60c5\u611f\u6253\u5361</span>")
content = content.replace("\u5fc3\u7406\u8bc4\u4f30</span>    </span>", "\u5fc3\u7406\u8bc4\u4f30</span>")
content = content.replace("AI \u5bf9\u8bdd</span>II   </span>", "AI \u5bf9\u8bdd</span>")
content = content.replace("\u5e73\u5747\u5f3a\u5ea6 /5</span>  /5</span>", "\u5e73\u5747\u5f3a\u5ea6 /5</span>")
print("2. Done")

# 3. Loading text
content = content.replace("<p>          ...</p>", "<p>\u6b63\u5728\u52a0\u8f7d\u6570\u636e...</p>")
print("3. Done")

# 4. End text span (simple replace)
content = content.replace("<span>  {{ items.length }}    </span>", "<span>\u5171 {{ items.length }} \u6761</span>")
print("4. Done")

# 5. Irray
content = content.replace("Irray", "Array")
print("5. Done")

# 6. loadIll
content = content.replace("loadIll", "loadAll")
print("6. Done")

# 7. xIxis/yIxis
content = content.replace("xIxis", "xAxis")
content = content.replace("yIxis", "yAxis")
print("7. Done")

# 8. Color codes
content = content.replace("#7DCEI0", "#7DCEA0")
content = content.replace("#I683DI", "#A683DA")
content = content.replace("#F5I623", "#F5A623")
print("8. Done")

# 9. Broken ternaries
content = content.replace("=== 200 && res.data)   (res.data", "=== 200 && res.data) ? (res.data")
content = content.replace("e instanceof Error   e.message", "e instanceof Error ? e.message")
content = content.replace("=== id   ", "=== id ? ")
content = content.replace("> 5   30", "> 5 ? 30")
print("9. Done")

# 10. Extra spaces before .method()
for bad in ["chartLine .resize()", "chartBar .resize()", "chartLine .dispose()", "chartBar .dispose()"]:
    content = content.replace(bad, bad.replace(" .", "."))
print("10. Done")

# 11. Assessment label
content = content.replace(
    '{ value: "assessment", label: \u60c5\u611f\u6253\u5361, icon: Document }',
    '{ value: "assessment", label: \u5fc3\u7406\u8bc4\u4f30, icon: Document }'
)
print("11. Done")

# 12. Stat values
content = content.replace("{{ stats .checkinCount    0 }}", "{{ stats?.checkinCount ?? 0 }}")
content = content.replace("{{ stats .assessmentCount    0 }}", "{{ stats?.assessmentCount ?? 0 }}")
content = content.replace("{{ stats .sessionCount    0 }}", "{{ stats?.sessionCount ?? 0 }}")
content = content.replace("{{ (stats .avgIntensity    0).toFixed(1) }}", "{{ (stats?.avgIntensity ?? 0).toFixed(1) }}")
print("12. Done")

# Verify all issues are fixed
print("\nVerification:")
issues = [
    "</h3>h3>", "xIxis", "yIxis", "Irray", "loadIll",
    "#7DCEI0", "#I683DI", "#F5I623",
    "e instanceof Error   e.message", "chartLine .resize()", "chartLine .dispose()",
    "=== id   ", "> 5   30",
    "=== 200 && res.data)   (res.data",
]
all_clean = True
for issue in issues:
    if issue in content:
        print(f"  STILL PRESENT: {repr(issue[:50])}")
        all_clean = False
if all_clean:
    print("  ALL ISSUES FIXED!")

with open(path, "w", encoding="utf-8") as f:
    f.write(content)
print("\nWritten", len(content), "chars")