# Coin Collection

Offline Android app for cataloguing coins.

## Get the test APK
Actions → Build APK → latest successful run → Artifacts.

Test builds use a temporary signing key: installing a newer one may require uninstalling
the old one, which **deletes its data**. Don't enter your real collection yet.

## Current (0.4.0)
Four tabs, dashboard, in-app camera and import, batch "save and add next", all detail fields,
pencil edit button, swipe between coins, full-screen zoom, search/sort/filter, press-and-hold
multi-select with bulk edit, undo delete, compare, PDF/CSV/JSON export, backup/restore, recycle bin.

## Not built yet
Automatic coin detection and background removal, PDF preview and field choice,
replace-on-import, UI/camera/migration/performance tests, final visual polish.

## Signed releases
Add the repository secrets `SIGNING_KEY_BASE64` and `SIGNING_PASSWORD`, then run the build.
Keep a private copy of the key: updates must be signed with the same one. Raise `versionCode`
for every release.
