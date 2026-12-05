# Entwicklungsregeln

## GitHub Actions und Speicherverwaltung

- Fertige APK-, MSI- und EXE-Dateien, die zum Download vorgesehen sind, ausschließlich als GitHub Release Assets, Prereleases oder Draft Releases bereitstellen.
- Keine doppelte Speicherung derselben Installationsdatei als Release und dauerhaftes Actions-Artefakt.
- Actions-Artefakte nur für notwendige Übergaben zwischen isolierten Jobs oder begründete Test- und Diagnosezwecke verwenden; für jeden Upload ausdrücklich `retention-days: 1` setzen.
- Notwendige Sicherheitsgrenzen zwischen Build, Signierung und Veröffentlichung, Prüfsummen, Zertifikatsprüfung, Tests und bestehende Update-Kompatibilität beibehalten.
- Keine Veröffentlichung aus Pull Requests oder nicht freigegebenen Zweigen. Bestehende Release-Kennzeichnungen, Sichtbarkeit und Schutzregeln respektieren. Bei wiederholten Builds identische Release-Tags nicht unnötig duplizieren; bestehende veröffentlichte Releases nicht ohne ausdrückliche Freigabe überschreiben.
- Bei jeder Workflow-Änderung alle Artefakt-Uploads, Downloads und Release-Pfade auf doppelte Speicherung prüfen. Neue Ausnahmen technisch begründen.
- Repository-Einstellungen, Sichtbarkeit, alte Releases und vorhandene Artefakte nicht ohne ausdrücklichen Auftrag verändern.
