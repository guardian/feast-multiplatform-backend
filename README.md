# Feast Multiplatform Backend - GraphQL

## What is it?

This is a Kotlin Multiplatform (KMP) library that provides GraphQL network integration and data fetching repositories for Guardian Feast client applications on **Android**, **iOS**, and **web**.

It encapsulates network communication, Apollo GraphQL query execution, response parsing, and exposes clean Kotlin coroutine / Swift async interfaces and Koin dependency injection modules.

---

## Scope of this library

### 1. Responsibilities
- **GraphQL Integration:** Manages GraphQL queries, operations, schema mapping, and serialization.
- **Repository Abstraction:** Exposes high-level data interfaces (`GraphQLRepository`) so client apps do not need to deal with GraphQL queries directly.
- **Cross-Platform Delivery:** Delivers Android AAR/JAR artifacts via Maven, iOS frameworks/Swift Packages via XCFramework, and JavaScript ES modules with TypeScript declarations via an npm-compatible archive.

### 2. Architecture & Modules
- **`backend:graphql`**: Internal module containing Apollo GraphQL configurations, generated query models, network execution logic, and endpoint providers.
- **`backend:api`**: Public-facing entry point exporting `GraphQLRepository`, platform-specific DI initialization functions (`androidFeastApiModule`, `iosFeastApiModule`), and Swift wrappers (`FeastIos`).

### 3. Versioning Strategy vs `library` Module
`backend` uses an independent versioning lifecycle from the root `library` module:
- **`backend` Modules (`backend:api` & `backend:graphql`):** Versioned independently via `backend/version.txt` (currently `1.0.0-alpha01`), following Semantic Versioning (SemVer) suited for network and API contract releases.
- **`library` Module:** Uses root `version.txt` corresponding to unit conversions and recipe scaling domain rules.

---

## How do I add a new query to the library?

1. Develop the GraphQL query in the tool of your choice - Postman, Hoppscotch, GraphiQL, etc.
2. Once you have it working as you intend, create a new .graphql file in `graphql/src/commonMain/graphql`
3. Name the file the same as your query name - ensure that it has a good descriptive name. Look at the examples
there to see how it works
4. Run `./gradlew :graphql:generateApolloSources` to update the models
5. Update `graphql/src/commonMain/kotlin/com/gu/recipe/backend/graphql/repository/ApolloRecipeGraphQlDataSource.kt` to create a query function on the internal interface
6. Update  `graphql/src/commonMain/kotlin/com/gu/recipe/backend/graphql/repository/RecipeGraphQlDataource.kt` to update the interface to agree with your modifications in stage 5
7. Update `api/src/commonMain/kotlin/com/gu/recipe/backend/repository/GraphQLRepositoryImpl.kt` to expose the query function on the public interface
8. Update `api/src/commonMain/kotlin/com/gu/recipe/backend/repository/GraphQLRepository.kt` to make the interface agree with your changes in stage 7
9. Update `api/src/jsMain/kotlin/com/gu/recipe/backend/FeastGraphQL.kt` to expose the public query function to Typescript
10. Do a local build and import into your project
11. You should have a new query method on your `GraphQLRepository` interface
---

## How to publish to Maven Central?

> This section will be filled once we have a release YAML file ready in the CI pipeline to publish to Maven Central.
## How to publish on local maven?

Follow the steps below to publish the `backend` library to your local maven repository(run command in terminal at the root of the project):
1. Gradle sync to make sure all dependencies are downloaded

#### For Android:
1. ./gradlew graphql:publishToMavenLocal
2. ./gradlew api:publishToMavenLocal
3. Published artifacts can be found in `~/.m2/repository/com/gu/feast-multiplatform-api/<version>` and `~/.m2/repository/com/gu/feast-multiplatform-graphql/<version>` respectively.

> Both need to be published for Android. We have defined the :api dependency in the consuming app. :graphql is pulled automatically by Gradle when building - but it still needs to be available independently on mavencentral/mavenlocal.

#### For iOS:
1. ./gradlew api:assembleFeastMultiplatformBackendXCFramework
2. The XCFramework can be found in `backend/api/build/XCFrameworks/release/FeastMultiplatformBackend.xcframework`. You can copy this framework to your iOS project and link it manually.

> We don't need to publish the :graphql module for iOS, as it is only used internally by the :api module and also exported in api module's XCFramework.

## iOS Setup

> This section will be filled up after confirming or by an iOS develper

## Browser TypeScript / Node.js

Both `api` and `graphql` have Kotlin/JS targets with Node.js and browser support.
Building the typed package requires Node.js 22 or newer and npm on `PATH`.
Build the combined library from the repository root:

```sh
./gradlew :api:packJavaScriptLibrary
```

The npm-compatible archive is written to `api/build/distributions/feast-multiplatform-backend-api-<version>.tgz`,
using the version from `version.txt`. It contains the API, GraphQL implementation, and Kotlin runtime modules;
there is no separate GraphQL package to install. The unpacked ES modules and `.d.mts` declarations
are available in `api/build/dist/js/typescriptLibrary`.

The build generates TypeScript schema and operation models from the same
`graphql/src/commonMain/graphql/schema.graphqls` and `.graphql` files used by Apollo Kotlin.
There are no separately maintained response models or additional network clients.
Code-generation dependencies are pinned in `api/typescript/package-lock.json` and installed with `npm ci`.
Changes to the schema or operations trigger regeneration during the Gradle package build.

Kotlin/JS build tools use `kotlin-js-store/yarn.lock`. The root Gradle build resolves
`serialize-javascript` to 7.1.4 and `ws` to 8.22.0. These overrides are needed because
Mocha 12 (which updates the serializer) is incompatible with Kotlin's test reporter,
and upstream KMP dependencies still request an affected exact `ws` version.
After changing these settings, regenerate the lock with `./gradlew kotlinUpgradeYarnLock`.
The `braces` advisory CVE-2026-93687 was withdrawn on 23 October 2026 as not
practically exploitable; it has no patched release and does not require an override.

Install the archive in the consuming TypeScript project:

```sh
npm install /absolute/path/to/feast-multiplatform-backend-api-<version>.tgz
```

```typescript
import { FeastGraphQL, type Regions } from "@guardian/feast-multiplatform-backend-api";

const api = new FeastGraphQL("https://your-feast-api.example");
const region: Regions = "northern";
try {
	const fronts = await api.getFrontByRegion(region, "all", 10);
	console.log(fronts);
	for (const front of fronts) {
		for (const item of front.items) {
			if (item.__typename === "RecipeReference") {
				console.log(item.recipe?.title);
			}
		}
	}
} finally {
	api.close();
}
```

The base URL has `/graphql` appended, matching the Android and iOS clients. Browser
requests use `fetch`, so the server must permit the consuming application's origin via CORS.
Use a modern browser bundler and TypeScript's `moduleResolution: "bundler"` (or `"nodenext"`
for Node.js) to resolve the ES modules and declarations.

The exported `FeastGraphQL` methods return native Promises of typed JavaScript objects:

- `searchPreview(terms, limit = 3)` returns `FeastSearchPreviewQuery`, containing matching recent terms, recipes, and chef profiles from one request.
- `getFrontByRegion(region, edition, recipesLimit)` returns `GetFrontsByRegionQuery["Front"]`.
- `getDishOfTheDayContainer(region, edition)` returns `GetDishOfTheDayRecipeQuery["Container"]`, including `null`.
- `getCuratedCollection(collectionId)` returns `CuratedContainerByIdQuery["curatedContainerById"]`, including `null`, and validates the UUID.
- `faciaChefSearch(limit, q?)` returns `FaciaChefSearchQuery["chefs"]`.
- `getRecipeBatch(recipeIds?)` returns `GetRecipeBatchQuery["recipes"]`.
- `close()` cancels pending requests and releases the client. Create a new instance to make further requests.

Generated `Regions` and `Editions` types restrict inputs to the schema's enum values:
regions are `northern`, `southern`, and `us`; editions are `all` and `meatfree`.
Invalid arguments, transport failures, and GraphQL errors reject the Promise.
Results use GraphQL field names, including `__typename` for narrowing union members, rather than Kotlin's
synthetic `onRecipeReference`-style properties. All generated schema and operation types are exported
from the npm package; prefer operation types for responses, because they describe the fields actually
selected by each query. Date/time and UUID scalars are strings; `RawJson` is `unknown`.
TypeScript types do not add runtime validation. Response parsing remains in Apollo Kotlin, and
the wrapper converts its serialized models to JavaScript objects internally.

Run generated TypeScript contract tests, wrapper runtime tests, and both modules' Kotlin/JS tests:

```sh
./gradlew :api:testJavaScriptLibrary :api:jsNodeTest :graphql:jsNodeTest
```

## Android Setup

Consumers only need to depend on `backend:api`. Transitive dependencies (including `backend:graphql`) are bundled automatically via Maven POM metadata:

// build.gradle.kts (module level)

dependencies {
implementation("com.gu:feast-multiplatform-api:<latest-version>") // e.g. 1.0.0-alpha01
}


### Authorization headers

The API module automatically installs a GraphQL HTTP interceptor. Update the token through the
resolved `FeastApiClient`; its value is sent as the `Authorization` header on every subsequent
GraphQL request.

```kotlin
val apiClient: FeastApiClient = koin.get()
apiClient.updateAuthToken("Bearer <token>")
```