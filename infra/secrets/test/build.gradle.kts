plugins {
  id("app.deckbox.kotlin.jvm")
}

dependencies {
  api(projects.infra.secrets.api)
}
