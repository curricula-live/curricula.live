package live.curricula.web.catalog;

import java.net.URI;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** Presentation-only contract: exact identities and nullable scientific observations. */
public final class FormalKnowledge {
    private FormalKnowledge() {}
    public record Publication(String canonicalManifestSha256,String corpusGeneration,String projectionManifestSha256) {}
    public record Scoped<T>(String scope,Publication projection,T result) {}
    public record Summary(String availability,String concept,int reviewedAlignments,int distinctDeclarations,List<String> formalSystems) {}
    public record Alignment(String id,String concept,String revisionId,String role,String predicate,String fingerprint,String rationale) {}
    public record DeclarationSummary(String revisionId,String name,String source,String formalSystem,String kind,
                                     String verificationStatus,String mathematicalStatus,Boolean directAdmission,Boolean independentlyRechecked) {}
    public record Evidence(Alignment alignment,DeclarationSummary declaration,String reviewState) {}
    public record Page<T>(String availability,List<T> items,int offset,int total) {}
    public record DeclarationResult(String availability,JsonNode declaration) {}
    public record Dependency(String predicate,String target,String referenceStatus,boolean inReviewedProjection) {}
    public record NativeResult(String scope,String corpusGeneration,String availability,Boolean inReviewedProjection,JsonNode declaration) {}

    public static String value(JsonNode node,String key) {
        if(node==null || !node.hasNonNull(key))return "Not recorded";
        var value=node.get(key);
        return value.isTextual()?value.asText():value.toString();
    }
    public static String sourceUrl(JsonNode node) {
        if(node==null || !node.hasNonNull("source_url"))return null;
        try {
            var uri=URI.create(node.get("source_url").asText());
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost()!=null && uri.getUserInfo()==null
                    ?uri.toASCIIString():null;
        }catch(IllegalArgumentException ex){return null;}
    }
    public static boolean validRevision(String value) {
        if(value==null||value.length()>4096)return false;
        try {
            var uri=URI.create(value);
            return "https".equals(uri.getScheme()) && "curricula.live".equals(uri.getHost())
                && uri.getUserInfo()==null && uri.getPort()==-1 && uri.getRawQuery()==null && uri.getRawFragment()==null
                && uri.getRawPath().startsWith("/id/formal-sciences/formal/")
                && uri.getRawPath().contains("/revision/") && uri.getRawPath().contains("/declaration/");
        }catch(IllegalArgumentException ex){return false;}
    }
    public static String message(String availability) {
        return switch(availability==null?"FORMAL_UNAVAILABLE":availability){
            case "AVAILABLE","FOUND_NATIVE_DECLARATION" -> "Formal declaration data available.";
            case "NO_REVIEWED_EVIDENCE" -> "No reviewed formal evidence in this publication. This does not establish that no formalization exists elsewhere.";
            case "INCOMPATIBLE_PUBLICATION" -> "The formal supplement is incompatible with the active canonical publication.";
            case "UNKNOWN_CONCEPT" -> "The concept is not present in the active publication.";
            case "NOT_IN_PROJECTION" -> "This exact declaration is outside the reviewed projection.";
            case "NOT_IN_SELECTED_SHARDS" -> "This exact declaration is outside the selected local native shards; global availability is unknown.";
            case "LOCAL_PARTITION_UNAVAILABLE" -> "Selected local native knowledge is unavailable.";
            default -> "Formal knowledge is temporarily unavailable.";
        };
    }
}
