# Room exported schemas

Room writes versioned JSON schema files here (e.g. `4.json`) via the
KSP argument `room.schemaLocation` configured in `app/build.gradle.kts`.

These files are generated at build time and are intentionally version-controlled so
migrations can be reviewed and verified against the real schema.
