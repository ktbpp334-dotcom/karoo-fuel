import json, os
n = int(os.environ["GITHUB_RUN_NUMBER"])
repo = os.environ["GITHUB_REPOSITORY"]
base = "https://github.com/" + repo + "/releases/latest/download"
m = {"label": "Karoo Fuel", "packageName": "io.github.ktbpp334.karoofuel", "latestApkUrl": base + "/karoo-fuel.apk", "latestVersion": "1.0." + str(n), "latestVersionCode": n, "developer": os.environ["GITHUB_REPOSITORY_OWNER"], "description": "Drink and fuel reminders with a beep, plus stamina and fuel tank estimates, based on temperature and power.", "releaseNotes": "Build " + str(n)}
json.dump(m, open("manifest.json", "w"), indent=2)
