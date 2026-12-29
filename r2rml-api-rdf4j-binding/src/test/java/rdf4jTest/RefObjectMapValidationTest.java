package rdf4jTest;

import eu.optique.r2rml.api.binding.rdf4j.RDF4JR2RMLMappingManager;
import eu.optique.r2rml.api.model.RefObjectMap;
import eu.optique.r2rml.api.model.TriplesMap;
import eu.optique.r2rml.api.model.impl.InvalidR2RMLMappingException;
import org.apache.commons.rdf.api.IRI;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.junit.Test;

import java.io.StringReader;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.Assert.*;

public class RefObjectMapValidationTest {

    private Collection<TriplesMap> parse(String objects) throws Exception {
        String rdf = "@prefix rr: <http://www.w3.org/ns/r2rml#> .\n"
                + "@prefix ex: <http://example.com/> .\n"
                + "ex:Orders rr:logicalTable [ rr:tableName \"orders\" ]; "
                + "rr:subjectMap [ rr:template \"http://example.com/order/{id}\" ]; "
                + "rr:predicateObjectMap [ rr:predicate ex:party; rr:objectMap " + objects + " ] .\n"
                + "ex:Buyers rr:logicalTable [ rr:tableName \"buyers\" ]; "
                + "rr:subjectMap [ rr:template \"http://example.com/buyer/{id}\" ] .\n"
                + "ex:Payers rr:logicalTable [ rr:tableName \"payers\" ]; "
                + "rr:subjectMap [ rr:template \"http://example.com/payer/{id}\" ] .";
        return RDF4JR2RMLMappingManager.getInstance().importMappings(
                Rio.parse(new StringReader(rdf), "http://example.com/", RDFFormat.TURTLE));
    }

    private void reject(String objects, String property) throws Exception {
        try {
            parse(objects);
            fail("Expected invalid " + property);
        } catch (InvalidR2RMLMappingException error) {
            assertTrue(error.getMessage(), error.getMessage().contains(property));
        }
    }

    @Test
    public void rejectsTwoParentsOnOneReference() throws Exception {
        reject("[ rr:parentTriplesMap ex:Buyers, ex:Payers; "
                + "rr:joinCondition [ rr:child \"party\"; rr:parent \"id\" ] ]", "rr:parentTriplesMap");
    }

    @Test
    public void rejectsOrphanJoinAlongsideOrdinaryObjectMap() throws Exception {
        reject("[ rr:column \"label\" ], [ rr:joinCondition "
                + "[ rr:child \"buyer\"; rr:parent \"id\" ] ]", "rr:parentTriplesMap");
    }

    @Test
    public void rejectsNonResourceReferences() throws Exception {
        reject("[ rr:parentTriplesMap \"buyers\" ]", "rr:parentTriplesMap");
        reject("[ rr:parentTriplesMap ex:Buyers; rr:joinCondition \"buyer=id\" ]", "rr:joinCondition");
    }

    @Test
    public void rejectsMalformedJoinColumns() throws Exception {
        reject("[ rr:parentTriplesMap ex:Buyers; rr:joinCondition [ rr:child \"buyer\" ] ]", "rr:parent");
        reject("[ rr:parentTriplesMap ex:Buyers; rr:joinCondition "
                + "[ rr:child \"buyer\", \"payer\"; rr:parent \"id\" ] ]", "rr:child");
        reject("[ rr:parentTriplesMap ex:Buyers; rr:joinCondition "
                + "[ rr:child \"buyer\"; rr:parent \"id\", \"other\" ] ]", "rr:parent");
        reject("[ rr:parentTriplesMap ex:Buyers; rr:joinCondition "
                + "[ rr:child ex:buyer; rr:parent \"id\" ] ]", "rr:child");
    }

    @Test
    public void allowsSeparateReferencesAndCompositeJoins() throws Exception {
        Collection<TriplesMap> maps = parse("[ rr:parentTriplesMap ex:Buyers; "
                + "rr:joinCondition [ rr:child \"tenant\"; rr:parent \"tenant\" ], "
                + "[ rr:child \"buyer\"; rr:parent \"id\" ] ], "
                + "[ rr:parentTriplesMap ex:Payers; "
                + "rr:joinCondition [ rr:child \"payer\"; rr:parent \"id\" ] ]");
        List<RefObjectMap> refs = maps.stream()
                .flatMap(tm -> tm.getPredicateObjectMaps().stream())
                .flatMap(pom -> pom.getRefObjectMaps().stream())
                .collect(Collectors.toList());
        assertEquals(2, refs.size());
        Set<String> joins = refs.stream()
                .flatMap(ref -> ref.getJoinConditions().stream().map(join ->
                        ((IRI) ref.getParentMap().getNode()).getIRIString()
                                + " " + join.getChild() + " " + join.getParent()))
                .collect(Collectors.toSet());
        assertEquals(Set.of("http://example.com/Buyers tenant tenant",
                "http://example.com/Buyers buyer id", "http://example.com/Payers payer id"), joins);
    }
}
