package rdf4jTest;

import eu.optique.r2rml.api.binding.rdf4j.RDF4JR2RMLMappingManager;
import eu.optique.r2rml.api.model.ObjectMap;
import eu.optique.r2rml.api.model.impl.InvalidR2RMLMappingException;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.junit.Test;

import java.io.StringReader;
import java.util.List;

import static org.junit.Assert.*;

public class TermMapSourceTest {
    private List<ObjectMap> parse(String objects) throws Exception {
        String rdf = "@prefix rr: <http://www.w3.org/ns/r2rml#> . "
                + "@prefix ex: <http://example.org/> . "
                + "ex:Trips rr:logicalTable [ rr:tableName \"TRIPS\" ]; "
                + "rr:subjectMap [ rr:template \"http://example.org/trip/{ID}\" ]; "
                + "rr:predicateObjectMap [ rr:predicate ex:site; rr:objectMap " + objects + " ] .";
        return RDF4JR2RMLMappingManager.getInstance()
                .importMappings(Rio.parse(new StringReader(rdf), "http://example.org/", RDFFormat.TURTLE))
                .iterator().next().getPredicateObjectMap(0).getObjectMaps();
    }

    private void reject(String objects, String counts) throws Exception {
        try {
            parse(objects);
            fail("Expected an invalid mapping for " + objects);
        } catch (InvalidR2RMLMappingException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(counts));
        }
    }

    @Test
    public void rejectsTemplateAndColumnOnOneObjectMap() throws Exception {
        reject("[ rr:template \"http://example.org/site/{PICKUP}\"; "
                + "rr:column \"DROPOFF_IRI\"; rr:termType rr:IRI ]",
                "rr:template=1, rr:column=1, rr:constant=0");
    }

    @Test
    public void rejectsColumnAndConstant() throws Exception {
        reject("[ rr:column \"SITE\"; rr:constant ex:defaultSite ]",
                "rr:template=0, rr:column=1, rr:constant=1");
    }

    @Test
    public void rejectsTemplateAndConstant() throws Exception {
        reject("[ rr:template \"http://example.org/site/{ID}\"; rr:constant ex:defaultSite ]",
                "rr:template=1, rr:column=0, rr:constant=1");
    }

    @Test
    public void rejectsTwoColumnValuesAlongsideAValidMap() throws Exception {
        reject("[ rr:column \"PICKUP\", \"DROPOFF\" ], [ rr:constant ex:defaultSite ]",
                "rr:template=0, rr:column=2, rr:constant=0");
    }

    @Test
    public void keepsSeparateObjectMaps() throws Exception {
        List<ObjectMap> maps = parse("[ rr:template \"http://example.org/site/{PICKUP}\" ], "
                + "[ rr:column \"DROPOFF_IRI\"; rr:termType rr:IRI ]");
        assertEquals(2, maps.size());
        assertTrue(maps.stream().anyMatch(m -> "DROPOFF_IRI".equals(m.getColumn())));
        assertTrue(maps.stream().anyMatch(m -> m.getTemplate() != null
                && "http://example.org/site/{PICKUP}".equals(m.getTemplateString())));
    }
}
