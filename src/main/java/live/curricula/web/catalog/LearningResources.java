package live.curricula.web.catalog;

import java.util.List;

public final class LearningResources {
    private LearningResources() {}
    public record Item(String id,String provider,String type,String title,String language,String url,
                       String category,String subcategory,String level,String difficulty,List<String> relations,String urlStatus) {
        public String kindLabel() {
            return switch(type) {
                case "ARTICLE" -> "Article";
                case "PROGRAMMING_PROBLEM" -> "Programming problem";
                case "THEORETICAL_EXERCISE" -> "Theory exercise";
                default -> "Learning resource";
            };
        }
    }
    public record Page(List<Item> items,int offset,int limit,int total,boolean hasMore,boolean preview) {}
}
