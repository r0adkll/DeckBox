#if (${PACKAGE_NAME} && ${PACKAGE_NAME} != "")package ${PACKAGE_NAME}

#end
#parse("File Header.java")
import app.deckbox.network.catalog.CatalogApi
import org.mobilenativefoundation.store.store5.Fetcher

class ${NAME}FetcherFactory(
  private val api: CatalogApi,
) {

  fun create(): Fetcher<${NAME}Store.Key, Unit /* TODO: Network Model */> {
    return Fetcher.ofResult { key ->
      TODO("Implement API")
    }
  }
}
