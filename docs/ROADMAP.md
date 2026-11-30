# Status & deviations

All eight phases are implemented. **None of it has been compiled yet**: the first CI run is the real test.
If the build fails, paste the error into Claude Code and fix forward.

## Phases
1. ✅ Skeleton, CI, theme, DataStore settings, floating bottom bar
2. ✅ Viewer (pager, zoom/pan/rotate, Media3 video, info sheet, slideshow, actions), Room, favorites
3. ✅ Albums (device/virtual/smart/trips, rename/pin/cover), Trash (MediaStore trash)
4. ✅ Search (filename, type, date, size, favorites, ML Kit labels + OCR cache, history)
5. ✅ Vault (PBKDF2 PIN, biometric, decoy, lock on background, FLAG_SECURE)
6. ✅ Editor, compress, video trim (Transformer), collage
7. ✅ Glance widget, shortcuts, backup/restore JSON, storage analyzer, duplicate finder (dHash)
8. ✅ Map (osmdroid, clustering), optional Discover feed (Unsplash API + user key)

## Deviations from the original spec (and why)
- **Unsplash Source** is discontinued → official Unsplash API with a user-supplied access key (Settings → About).
- **Sensitive-content auto-blur dropped**: ML Kit has no on-device nudity/sensitive model. Image Labeling is not a safe substitute.
- **Face clustering → "people" tag**: ML Kit Face Detection gives boxes/landmarks, not embeddings, so it can't group by person. Faces are detected and searchable as "face / people".
- **Auto-purge trash via WorkManager dropped**: Android requires a user consent dialog to delete media, so no background job can do it. Trash uses MediaStore's own 30-day expiry; "Delete older than N days" asks for confirmation.
- **Writes need newer Android**: trash/delete/restore/overwrite need Android 11+; saving copies (editor, collage, compress, trim, vault restore) needs Android 10+. Older devices show a message instead of failing silently. Consider raising minSdk to 30.
- **Blur behind bar → translucency** (true backdrop blur isn't reliable in Compose on API 26+).
- **EncryptedSharedPreferences replaced** by salted PBKDF2 (120k iterations) hashes in DataStore. Vault files live in app-private storage and are not additionally encrypted.
- **Live Photo / RAW decoding not included**; GIF and HEIC work through Coil.
- **Dropped settings** (not implemented, so no dead toggles): font weight, UI density, global animation speed / reduce-motion, free crop handles (crop is aspect + zoom), drag-to-reorder tabs (up/down buttons instead), include-patterns for hidden folders (exclude only).
- **Font**: system font; drop Inter / Space Grotesk `.ttf` into `res/font` and update `ui/theme/Type.kt`.
- **Sort "Newest"** uses date added (not date taken) so grouping and ordering always agree.

## Next steps
1. Push, let CI build, fix compile errors.
2. Test on a real device: permissions flow, partial photo access (Android 14), trash/delete consent dialogs, vault round trip.
3. Add Inter font, set `REPO_URL` in `SettingsScreen.kt`, consider minSdk 30.
