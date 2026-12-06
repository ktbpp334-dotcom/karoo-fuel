import json, os
n = int(os.environ["GITHUB_RUN_NUMBER"])
repo = os.environ["GITHUB_REPOSITORY"]
base = "https://github.com/" + repo + "/releases/latest/download"
m = {"label": "Karoo Fuel", "packageName": "io.hammerhead.karooexttemplate", "latestApkUrl": base + "/karoo-fuel.apk", "latestVersion": "1.0." + str(n), "latestVersionCode": n, "developer": os.environ["GITHUB_REPOSITORY_OWNER"], "description": "Drink and fuel reminders with a beep, based on temperature and work (kJ).", "releaseNotes": "Build " + str(n)}
json.dump(m, open("manifest.json", "w"), indent=2)
