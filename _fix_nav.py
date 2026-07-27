# Fix TrendsView.vue - add null safety to chart operations
import re

path = "D:/Mental_Health_Management_System/mindbridge-web/src/views/user/TrendsView.vue"
with open(path, "r", encoding="utf-8") as f:
    c = f.read()

# Chart operations that need null checks
c = c.replace("chartLine.resize()", "chartLine?.resize()")
c = c.replace("chartBar.resize()", "chartBar?.resize()")
c = c.replace("chartLine.dispose()", "chartLine?.dispose()")
c = c.replace("chartBar.dispose()", "chartBar?.dispose()")

with open(path, "w", encoding="utf-8") as f:
    f.write(c)
print("TrendsView.vue: null checks added for chart operations")

# Fix MainLayout.vue - add :key to router-view
path2 = "D:/Mental_Health_Management_System/mindbridge-web/src/views/layout/MainLayout.vue"
with open(path2, "r", encoding="utf-8") as f:
    c2 = f.read()

if "<router-view :key=\"$route.fullPath\" />" not in c2:
    c2 = c2.replace("<router-view />", "<router-view :key=\"$route.fullPath\" />")
    with open(path2, "w", encoding="utf-8") as f:
        f.write(c2)
    print("MainLayout.vue: added :key=\"$route.fullPath\" to <router-view>")
else:
    print("MainLayout.vue: already has :key")

print("All fixes done")