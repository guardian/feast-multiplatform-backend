package com.gu.recipe.backend.repository

import com.gu.recipe.backend.exceptions.toRepositoryException
import com.gu.recipe.backend.graphql.GraphQlResult
import com.gu.recipe.backend.graphql.generated.CuratedContainerByIdQuery
import com.gu.recipe.backend.graphql.generated.FaciaChefSearchQuery
import com.gu.recipe.backend.graphql.generated.FeastSearchPreviewQuery
import com.gu.recipe.backend.graphql.generated.GetDishOfTheDayRecipeQuery
import com.gu.recipe.backend.graphql.generated.GetFrontsByRegionQuery
import com.gu.recipe.backend.graphql.generated.GetRecipeBatchQuery
import com.gu.recipe.backend.graphql.generated.PopularSearchTermsQuery
import com.gu.recipe.backend.graphql.generated.FaciaRecipeSearchQuery
import com.gu.recipe.backend.graphql.generated.type.SortableDates
import com.gu.recipe.backend.graphql.generated.type.Editions
import com.gu.recipe.backend.graphql.generated.type.Regions
import com.gu.recipe.backend.graphql.repository.RecipeGraphQlDataSource

internal class GraphQlRepositoryImpl(
    private val dataSource: RecipeGraphQlDataSource,
) : GraphQLRepository {

    override suspend fun popularSearchTerms(
        limit: Int,
    ): PopularSearchTermsQuery.Data {
        require(limit > 0) { "Popular search terms limit must be greater than zero" }
        return dataSource.popularSearchTerms(limit).getOrThrow()
    }

    override suspend fun searchPreview(
        terms: String,
        limit: Int,
    ): FeastSearchPreviewQuery.Data {
        val trimmedTerms = terms.trim()
        require(trimmedTerms.isNotBlank()) { "Search terms must not be blank" }
        require(limit > 0) { "Search limit must be greater than zero" }

        return dataSource.searchPreview(trimmedTerms, limit).getOrThrow()
    }

    override suspend fun getFrontByRegion(
        region: Regions,
        edition: Editions,
        recipesLimit: Int,
    ): List<GetFrontsByRegionQuery.Front> =
        dataSource.getFrontByRegion(region, edition, recipesLimit).getOrThrow()

    override suspend fun getDishOfTheDayContainer(
        region: Regions,
        edition: Editions,
    ): GetDishOfTheDayRecipeQuery.Container? =
        dataSource.getDishOfTheDayContainer(region, edition).getOrThrow()

    override suspend fun getCuratedCollection(
        collectionId: String,
    ): CuratedContainerByIdQuery.CuratedContainerById? {
        if (!UUID_REGEX.matches(collectionId)) {
            throw IllegalArgumentException("Invalid collectionId UUID: $collectionId")
        }

        return dataSource.getCuratedCollection(collectionId).getOrThrow()
    }
    
    override suspend fun faciaRecipeSearch(
        query: String,
        celebrationId: String?,
        dietId: String?,
        uprateByDate: String?,
    ): FaciaRecipeSearchQuery.Search? {
        val actualDateField = uprateByDate?.let { SortableDates.valueOf(it) }
        return dataSource.faciaRecipeSearch(query, celebrationId, dietId, actualDateField).getOrThrow()
    }

    override suspend fun faciaChefSearch(
        limit: Int,
        q: String?,
        ids: Array<String>?
    ): List<FaciaChefSearchQuery.Chef> =
        dataSource.faciaChefSearch(limit, q, ids).getOrThrow()

    override suspend fun getRecipeBatch(
        recipeIds: List<String>?,
    ): List<GetRecipeBatchQuery.Recipe> =
        dataSource.getRecipeBatch(recipeIds).getOrThrow()
}

private fun <T> GraphQlResult<T>.getOrThrow(): T = when (this) {
    is GraphQlResult.Success -> value
    is GraphQlResult.Failure -> {
        throw error.toRepositoryException()
    }
}

private val UUID_REGEX = Regex(
    "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-"
            + "[1-5][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$",
)