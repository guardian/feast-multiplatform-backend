import { FeastGraphQL as KotlinFeastGraphQL } from "./kotlin/feast-multiplatform-backend-api.mjs";
import type {
  CuratedContainerByIdQuery,
  CuratedContainerByIdQueryVariables,
  FaciaChefSearchQuery,
  FaciaChefSearchQueryVariables,
  FaciaRecipeSearchQuery,
  FaciaRecipeSearchQueryVariables,
  FeastSearchPreviewQuery,
  FeastSearchPreviewQueryVariables,
  GetDishOfTheDayRecipeQuery,
  GetDishOfTheDayRecipeQueryVariables,
  GetFrontsByRegionQuery,
  GetFrontsByRegionQueryVariables,
  GetRecipeBatchQuery,
  PopularSearchTermsQuery,
  PopularSearchTermsQueryVariables,
} from "./models.js";

export type * from "./schema.js";
export type * from "./models.js";

export class FeastGraphQL {
  private readonly client: KotlinFeastGraphQL;

  constructor(baseUrl: string) {
    this.client = new KotlinFeastGraphQL(baseUrl);
  }

  async popularSearchTerms(
    limit: PopularSearchTermsQueryVariables["limit"] = 5,
  ): Promise<PopularSearchTermsQuery> {
    return JSON.parse(await this.client.popularSearchTerms(limit));
  }

  async searchPreview(
    terms: FeastSearchPreviewQueryVariables["terms"],
    limit: FeastSearchPreviewQueryVariables["limit"] = 3,
  ): Promise<FeastSearchPreviewQuery> {
    return JSON.parse(await this.client.searchPreview(terms, limit));
  }

  async getFrontByRegion(
    region: GetFrontsByRegionQueryVariables["region"],
    edition: GetFrontsByRegionQueryVariables["edition"],
    recipesLimit: GetFrontsByRegionQueryVariables["recipesLimit2"],
  ): Promise<GetFrontsByRegionQuery["Front"]> {
    return JSON.parse(await this.client.getFrontByRegion(region, edition, recipesLimit));
  }

  async getDishOfTheDayContainer(
    region: GetDishOfTheDayRecipeQueryVariables["region"],
    edition: GetDishOfTheDayRecipeQueryVariables["edition"],
  ): Promise<GetDishOfTheDayRecipeQuery["Container"]> {
    return JSON.parse(await this.client.getDishOfTheDayContainer(region, edition));
  }

  async getCuratedCollection(
    collectionId: CuratedContainerByIdQueryVariables["collectionId"],
  ): Promise<CuratedContainerByIdQuery["curatedContainerById"]> {
    return JSON.parse(await this.client.getCuratedCollection(collectionId));
  }

  async faciaRecipeSearch(
    query: FaciaRecipeSearchQueryVariables["query"],
    celebrationId: string | null = null,
    dietId: string | null = null,
    uprateByDate: FaciaRecipeSearchQueryVariables["uprateByDate"] = null,
  ): Promise<FaciaRecipeSearchQuery["search"]> {
    return JSON.parse(await this.client.faciaRecipeSearch(query, celebrationId, dietId, uprateByDate));
  }

  async faciaChefSearch(
    limit: FaciaChefSearchQueryVariables["limit"],
    q: FaciaChefSearchQueryVariables["q"] = null,
    idList: Array<string> | null = null,
  ): Promise<FaciaChefSearchQuery["chefs"]> {
    return JSON.parse(await this.client.faciaChefSearch(limit, q, idList));
  }

  async getRecipeBatch(
    recipeIds: Array<string> | null = null,
  ): Promise<GetRecipeBatchQuery["recipes"]> {
    return JSON.parse(await this.client.getRecipeBatch(recipeIds));
  }

  close(): void {
    this.client.close();
  }
}