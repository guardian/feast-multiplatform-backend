package com.gu.recipe.backend.repository

import com.gu.recipe.backend.exceptions.GraphQLMissingDataException
import com.gu.recipe.backend.exceptions.GraphQLResponseException
import com.gu.recipe.backend.exceptions.GraphQLTransportException
import com.gu.recipe.backend.exceptions.GraphQLUnexpectedException
import com.gu.recipe.backend.graphql.GraphQLError
import com.gu.recipe.backend.graphql.GraphQlResult
import com.gu.recipe.backend.graphql.generated.CuratedContainerByIdQuery
import com.gu.recipe.backend.graphql.generated.FaciaChefSearchQuery
import com.gu.recipe.backend.graphql.generated.FaciaRecipeSearchQuery
import com.gu.recipe.backend.graphql.generated.FeastSearchPreviewQuery
import com.gu.recipe.backend.graphql.generated.GetDishOfTheDayRecipeQuery
import com.gu.recipe.backend.graphql.generated.GetFrontsByRegionQuery
import com.gu.recipe.backend.graphql.generated.GetRecipeBatchQuery
import com.gu.recipe.backend.graphql.generated.PopularSearchTermsQuery
import com.gu.recipe.backend.graphql.generated.type.Editions
import com.gu.recipe.backend.graphql.generated.type.Regions
import com.gu.recipe.backend.graphql.generated.type.SortableDates
import com.gu.recipe.backend.graphql.repository.RecipeGraphQlDataSource
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

class GraphQlRepositoryImplTest {

    @Test
    fun `popularSearchTerms forwards the default limit and preserves results`() = runTest {
        val terms = listOf(
            PopularSearchTermsQuery.RecentSearchTerm("chicken", 45),
            PopularSearchTermsQuery.RecentSearchTerm("soup", 18),
            PopularSearchTermsQuery.RecentSearchTerm("chicken", 12),
        )
        val expected = PopularSearchTermsQuery.Data(terms)
        val dataSource = FakeRecipeGraphQlDataSource(
            popularSearchTermsResult = GraphQlResult.Success(expected),
        )

        val result = GraphQlRepositoryImpl(dataSource).popularSearchTerms()

        assertSame(expected, result)
        assertEquals(terms, result.recentSearchTerms)
        assertEquals(5, dataSource.capturedPopularSearchTermsLimit)
        assertEquals(1, dataSource.popularSearchTermsCalls)
    }

    @Test
    fun `popularSearchTerms forwards an explicit limit and accepts an empty list`() = runTest {
        val expected = emptyPopularSearchTermsData()
        val dataSource = FakeRecipeGraphQlDataSource(
            popularSearchTermsResult = GraphQlResult.Success(expected),
        )

        val result = GraphQlRepositoryImpl(dataSource).popularSearchTerms(limit = 8)

        assertSame(expected, result)
        assertEquals(8, dataSource.capturedPopularSearchTermsLimit)
        assertEquals(1, dataSource.popularSearchTermsCalls)
    }

    @Test
    fun `popularSearchTerms rejects invalid limits before loading data`() = runTest {
        val dataSource = FakeRecipeGraphQlDataSource()
        val repository = GraphQlRepositoryImpl(dataSource)

        assertFailsWith<IllegalArgumentException> { repository.popularSearchTerms(limit = 0) }
        assertFailsWith<IllegalArgumentException> { repository.popularSearchTerms(limit = -1) }

        assertEquals(0, dataSource.popularSearchTermsCalls)
        assertNull(dataSource.capturedPopularSearchTermsLimit)
    }

    @Test
    fun `popularSearchTerms maps failures to repository exceptions`() = runTest {
        val transportCause = IllegalStateException("Network unavailable")
        val unexpectedCause = IllegalStateException("Invalid response")
        val failures = listOf(
            GraphQLError.GraphQL(listOf("Popular terms failed")) to GraphQLResponseException::class,
            GraphQLError.Transport(transportCause) to GraphQLTransportException::class,
            GraphQLError.MissingData to GraphQLMissingDataException::class,
            GraphQLError.Unexpected(unexpectedCause) to GraphQLUnexpectedException::class,
        )

        failures.forEach { (failure, exceptionClass) ->
            val repository = GraphQlRepositoryImpl(
                FakeRecipeGraphQlDataSource(
                    popularSearchTermsResult = GraphQlResult.Failure(failure),
                ),
            )

            val exception = assertFailsWith(exceptionClass) {
                repository.popularSearchTerms()
            }
            when (failure) {
                is GraphQLError.Transport -> assertSame(transportCause, exception.cause)
                is GraphQLError.Unexpected -> assertSame(unexpectedCause, exception.cause)
                else -> Unit
            }
        }
    }

    @Test
    fun `popularSearchTerms propagates cancellation`() = runTest {
        val cancellationException = CancellationException("Popular terms cancelled")
        val repository = GraphQlRepositoryImpl(
            FakeRecipeGraphQlDataSource(
                popularSearchTermsException = cancellationException,
            ),
        )

        val exception = assertFailsWith<CancellationException> {
            repository.popularSearchTerms()
        }

        assertSame(cancellationException, exception)
    }

    @Test
    fun `searchPreview forwards trimmed terms and the default limit`() = runTest {
        val expected = emptySearchPreviewData()
        val dataSource = FakeRecipeGraphQlDataSource(
            searchPreviewResult = GraphQlResult.Success(expected),
        )

        val result = GraphQlRepositoryImpl(dataSource).searchPreview("  soup  ")

        assertSame(expected, result)
        assertEquals("soup", dataSource.capturedSearchPreviewTerms)
        assertEquals(3, dataSource.capturedSearchPreviewLimit)
        assertEquals(1, dataSource.searchPreviewCalls)
    }

    @Test
    fun `searchPreview forwards an explicit limit`() = runTest {
        val dataSource = FakeRecipeGraphQlDataSource()

        GraphQlRepositoryImpl(dataSource).searchPreview("soup", limit = 8)

        assertEquals("soup", dataSource.capturedSearchPreviewTerms)
        assertEquals(8, dataSource.capturedSearchPreviewLimit)
    }

    @Test
    fun `searchPreview rejects invalid input before loading data`() = runTest {
        val dataSource = FakeRecipeGraphQlDataSource()
        val repository = GraphQlRepositoryImpl(dataSource)

        assertFailsWith<IllegalArgumentException> { repository.searchPreview(" \t\n ") }
        assertFailsWith<IllegalArgumentException> { repository.searchPreview("soup", limit = 0) }
        assertFailsWith<IllegalArgumentException> { repository.searchPreview("soup", limit = -1) }

        assertEquals(0, dataSource.searchPreviewCalls)
        assertNull(dataSource.capturedSearchPreviewTerms)
        assertNull(dataSource.capturedSearchPreviewLimit)
    }

    @Test
    fun `searchPreview preserves generated result groups ordering duplicates and nullable fields`() = runTest {
        val suggestions = listOf(
            FeastSearchPreviewQuery.RecentSearchTerm("soup", null, 0.75, 4, 2),
            FeastSearchPreviewQuery.RecentSearchTerm("soup", 1.0, null, 1, 1),
            FeastSearchPreviewQuery.RecentSearchTerm("soup", null, null, 1, 0),
        )
        val recipes = listOf(
            FeastSearchPreviewQuery.Recipe(
                id = "recipe-2",
                title = null,
                featuredImage = null,
                contributors = emptyList(),
                diets = listOf("vegetarian"),
            ),
            FeastSearchPreviewQuery.Recipe(
                id = "recipe-1",
                title = "Soup",
                featuredImage = FeastSearchPreviewQuery.FeaturedImage(null),
                contributors = listOf(FeastSearchPreviewQuery.Contributor("Jane Chef")),
                diets = emptyList(),
            ),
            FeastSearchPreviewQuery.Recipe("recipe-2", "Duplicate", null, emptyList(), emptyList()),
        )
        val chefs = listOf(
            FeastSearchPreviewQuery.Chef(
                __typename = "ChefBio",
                onChefBio = FeastSearchPreviewQuery.OnChefBio("chef-2", "Kitchen Team", null),
            ),
            FeastSearchPreviewQuery.Chef(
                __typename = "ChefBio",
                onChefBio = FeastSearchPreviewQuery.OnChefBio("chef-1", "Jane Chef", null),
            ),
        )
        val expected = FeastSearchPreviewQuery.Data(suggestions, recipes, chefs)
        val repository = GraphQlRepositoryImpl(
            FakeRecipeGraphQlDataSource(searchPreviewResult = GraphQlResult.Success(expected)),
        )

        val result = repository.searchPreview("soup")

        assertSame(expected, result)
        assertEquals(suggestions, result.recentSearchTerms)
        assertEquals(recipes, result.recipes)
        assertEquals(chefs, result.chefs)
        assertNull(result.recipes.first().title)
        assertNull(result.recipes.first().featuredImage)
        assertNull(result.chefs.last().onChefBio?.bylineImageUrl)
    }

    @Test
    fun `searchPreview returns empty generated result groups successfully`() = runTest {
        val expected = emptySearchPreviewData()
        val repository = GraphQlRepositoryImpl(
            FakeRecipeGraphQlDataSource(searchPreviewResult = GraphQlResult.Success(expected)),
        )

        assertSame(expected, repository.searchPreview("missing"))
    }

    @Test
    fun `searchPreview maps all GraphQL failures to repository exceptions`() = runTest {
        val transportCause = IllegalStateException("Network unavailable")
        val unexpectedCause = IllegalStateException("Invalid response")
        val failures = listOf(
            GraphQLError.GraphQL(listOf("Search failed")) to GraphQLResponseException::class,
            GraphQLError.Transport(transportCause) to GraphQLTransportException::class,
            GraphQLError.MissingData to GraphQLMissingDataException::class,
            GraphQLError.Unexpected(unexpectedCause) to GraphQLUnexpectedException::class,
        )

        failures.forEach { (failure, exceptionClass) ->
            val repository = GraphQlRepositoryImpl(
                FakeRecipeGraphQlDataSource(searchPreviewResult = GraphQlResult.Failure(failure)),
            )

            val exception = assertFailsWith(exceptionClass) { repository.searchPreview("soup") }
            when (failure) {
                is GraphQLError.Transport -> assertSame(transportCause, exception.cause)
                is GraphQLError.Unexpected -> assertSame(unexpectedCause, exception.cause)
                else -> Unit
            }
        }
    }

    @Test
    fun `searchPreview propagates cancellation`() = runTest {
        val cancellationException = CancellationException("Search cancelled")
        val repository = GraphQlRepositoryImpl(
            FakeRecipeGraphQlDataSource(searchPreviewException = cancellationException),
        )

        val exception = assertFailsWith<CancellationException> {
            repository.searchPreview("soup")
        }

        assertSame(cancellationException, exception)
    }

    @Test
    fun `getCuratedCollection returns nullable successful values`() = runTest {
        val dataSource = FakeRecipeGraphQlDataSource(
            curatedResult = GraphQlResult.Success(null),
        )
        val repository = GraphQlRepositoryImpl(dataSource)
        val collectionId = "123e4567-e89b-12d3-a456-426614174000"

        val result = repository.getCuratedCollection(collectionId)

        assertNull(result)
        assertEquals(collectionId, dataSource.capturedCollectionId)
    }

    @Test
    fun `getDishOfTheDayContainer returns nullable successful values`() = runTest {
        val repository = GraphQlRepositoryImpl(
            FakeRecipeGraphQlDataSource(
                dishOfTheDayResult = GraphQlResult.Success(null),
            ),
        )

        assertNull(repository.getDishOfTheDayContainer(Regions.northern, Editions.all))
    }

    @Test
    fun `getFrontByRegion throws a repository exception for GraphQL errors`() = runTest {
        val repository = GraphQlRepositoryImpl(
            FakeRecipeGraphQlDataSource(
                frontsResult = GraphQlResult.Failure(
                    GraphQLError.GraphQL(listOf("First error", "Second error")),
                ),
            ),
        )

        val exception = assertFailsWith<GraphQLResponseException> {
            repository.getFrontByRegion(Regions.northern, Editions.all, recipesLimit = 2)
        }

        assertEquals("First error\nSecond error", exception.message)
        assertEquals(listOf("First error", "Second error"), exception.messages)
    }

    @Test
    fun `getFrontByRegion preserves transport failure causes`() = runTest {
        val cause = IllegalStateException("Network unavailable")
        val repository = GraphQlRepositoryImpl(
            FakeRecipeGraphQlDataSource(
                frontsResult = GraphQlResult.Failure(GraphQLError.Transport(cause)),
            ),
        )

        val exception = assertFailsWith<GraphQLTransportException> {
            repository.getFrontByRegion(Regions.northern, Editions.all, recipesLimit = 2)
        }

        assertEquals("GraphQL transport request failed", exception.message)
        assertSame(cause, exception.cause)
    }

    @Test
    fun `getFrontByRegion exposes unexpected failures`() = runTest {
        val cause = IllegalStateException("Invalid response")
        val repository = GraphQlRepositoryImpl(
            FakeRecipeGraphQlDataSource(
                frontsResult = GraphQlResult.Failure(GraphQLError.Unexpected(cause)),
            ),
        )

        val exception = assertFailsWith<GraphQLUnexpectedException> {
            repository.getFrontByRegion(Regions.northern, Editions.all, recipesLimit = 2)
        }

        assertEquals("Unexpected GraphQL error", exception.message)
        assertSame(cause, exception.cause)
    }

    @Test
    fun `getFrontByRegion propagates cancellation`() = runTest {
        val cancellationException = CancellationException("Request cancelled")
        val repository = GraphQlRepositoryImpl(
            FakeRecipeGraphQlDataSource(
                frontsException = cancellationException,
            ),
        )

        val exception = assertFailsWith<CancellationException> {
            repository.getFrontByRegion(Regions.northern, Editions.all, recipesLimit = 2)
        }
        assertSame(cancellationException, exception)
    }

    @Test
    fun `getCuratedCollection throws a repository exception for missing data`() = runTest {
        val repository = GraphQlRepositoryImpl(
            FakeRecipeGraphQlDataSource(
                curatedResult = GraphQlResult.Failure(GraphQLError.MissingData),
            ),
        )

        val exception = assertFailsWith<GraphQLMissingDataException> {
            repository.getCuratedCollection("123e4567-e89b-12d3-a456-426614174000")
        }

        assertEquals("Response did not contain data", exception.message)
    }

    @Test
    fun `getCuratedCollection validates collection IDs before loading data`() = runTest {
        val dataSource = FakeRecipeGraphQlDataSource()
        val repository = GraphQlRepositoryImpl(dataSource)

        val exception = assertFailsWith<IllegalArgumentException> {
            repository.getCuratedCollection("not-a-uuid")
        }

        assertEquals("Invalid collectionId UUID: not-a-uuid", exception.message)
        assertNull(dataSource.capturedCollectionId)
    }
}

private class FakeRecipeGraphQlDataSource(
    private val popularSearchTermsResult: GraphQlResult<PopularSearchTermsQuery.Data> =
        GraphQlResult.Success(emptyPopularSearchTermsData()),
    private val popularSearchTermsException: CancellationException? = null,
    private val searchPreviewResult: GraphQlResult<FeastSearchPreviewQuery.Data> =
        GraphQlResult.Success(emptySearchPreviewData()),
    private val searchPreviewException: CancellationException? = null,
    private val frontsResult: GraphQlResult<List<GetFrontsByRegionQuery.Front>> =
        GraphQlResult.Success(emptyList()),
    private val frontsException: CancellationException? = null,
    private val dishOfTheDayResult: GraphQlResult<GetDishOfTheDayRecipeQuery.Container?> =
        GraphQlResult.Success(null),
    private val curatedResult: GraphQlResult<CuratedContainerByIdQuery.CuratedContainerById?> =
        GraphQlResult.Success(null),
    private val faciaSearchResult: GraphQlResult<FaciaRecipeSearchQuery.Search?> =
        GraphQlResult.Success(null),
    private val faciaChefSearchResult: GraphQlResult<List<FaciaChefSearchQuery.Chef>> =
        GraphQlResult.Success(emptyList()),
    private val recipeBatchResult: GraphQlResult<List<GetRecipeBatchQuery.Recipe>> =
        GraphQlResult.Success(emptyList()),
) : RecipeGraphQlDataSource {

    var capturedCollectionId: String? = null
    var capturedPopularSearchTermsLimit: Int? = null
    var popularSearchTermsCalls: Int = 0
    var capturedSearchPreviewTerms: String? = null
    var capturedSearchPreviewLimit: Int? = null
    var searchPreviewCalls: Int = 0

    override suspend fun popularSearchTerms(
        limit: Int,
    ): GraphQlResult<PopularSearchTermsQuery.Data> {
        popularSearchTermsCalls += 1
        capturedPopularSearchTermsLimit = limit
        popularSearchTermsException?.let { throw it }
        return popularSearchTermsResult
    }

    override suspend fun searchPreview(
        terms: String,
        limit: Int,
    ): GraphQlResult<FeastSearchPreviewQuery.Data> {
        searchPreviewCalls += 1
        capturedSearchPreviewTerms = terms
        capturedSearchPreviewLimit = limit
        searchPreviewException?.let { throw it }
        return searchPreviewResult
    }

    override suspend fun getFrontByRegion(
        region: Regions,
        edition: Editions,
        recipesLimit: Int,
    ): GraphQlResult<List<GetFrontsByRegionQuery.Front>> {
        frontsException?.let { throw it }
        return frontsResult
    }

    override suspend fun getDishOfTheDayContainer(
        region: Regions,
        edition: Editions,
    ): GraphQlResult<GetDishOfTheDayRecipeQuery.Container?> = dishOfTheDayResult

    override suspend fun getCuratedCollection(
        collectionId: String,
    ): GraphQlResult<CuratedContainerByIdQuery.CuratedContainerById?> {
        capturedCollectionId = collectionId
        return curatedResult
    }

    override suspend fun faciaRecipeSearch(
        query: String,
        celebrationId: String?,
        dietId: String?,
        uprateByDate: SortableDates?,
    ): GraphQlResult<FaciaRecipeSearchQuery.Search?> = faciaSearchResult

    override suspend fun faciaChefSearch(
        limit: Int,
        q: String?,
        ids: Array<String>?,
    ): GraphQlResult<List<FaciaChefSearchQuery.Chef>> = faciaChefSearchResult

    override suspend fun getRecipeBatch(
        recipeIds: List<String>?,
    ): GraphQlResult<List<GetRecipeBatchQuery.Recipe>> = recipeBatchResult
}

private fun emptySearchPreviewData() =
    FeastSearchPreviewQuery.Data(emptyList(), emptyList(), emptyList())

private fun emptyPopularSearchTermsData() =
    PopularSearchTermsQuery.Data(emptyList())
