package live.curricula.web.catalog;

import java.util.List;

public final class LearningResources {
    private LearningResources() {}
    public record Item(String id,String provider,String type,String title,String language,String url,
                       String category,String subcategory,String level,String difficulty,List<String> relations,String urlStatus) {
        public String providerLabel() {
            return switch(provider) {
                case "pbinfo" -> "PbInfo";
                case "exercism" -> "Exercism";
                case "nng" -> "Natural Number Game";
                case "mil" -> "Mathematics in Lean";
                case "discrete" -> "Discrete Mathematics";
                case "codeforces" -> "Codeforces";
                case "cses" -> "CSES";
                case "atcoder" -> "AtCoder";
                default -> provider;
            };
        }
        public String kindLabel() {
            return switch(type) {
                case "ARTICLE" -> "Article";
                case "PROGRAMMING_PROBLEM" -> "Programming problem";
                case "THEORETICAL_EXERCISE" -> "Theory exercise";
                case "MATHEMATICAL_EXERCISE" -> "Mathematical exercise";
                case "FORMAL_PROOF_EXERCISE" -> "Formal reasoning";
                default -> "Learning resource";
            };
        }
    }
    public record Page(List<Item> items,int offset,int limit,int total,boolean hasMore,boolean preview) {}
}
