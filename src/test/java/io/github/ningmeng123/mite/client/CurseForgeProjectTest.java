package io.github.ningmeng123.mite.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

/** @author NingMeng123 */
class CurseForgeProjectTest {
    @ParameterizedTest
    @CsvSource({
            "0.4.2-PreView1, 0.4.2-PreView1, false",
            "0.4.2,          0.4.2-PreView1, false",
            "0.4.2-PreView1, 0.4.2,          true",
            "0.4.2-DEV3,     0.4.2-PreView1, true",
            "0.4.2-PreView2, 0.4.2-PreView10,true",
            "0.3.8,          0.3.8-bugfix1,  true",
            "0.3.8-bugfix1,  0.3.8,          false",
            "0.4.9,          0.4.10,         true"
    })
    void comparesProjectVersions(String installed, String published, boolean newer) {
        String json = """
                {"data":[{"id":42,"projectId":1783573,"fileName":"MITE-Modern-%s.jar",
                "displayName":"MITE-Modern-0.4.1.jar","gameVersions":["NeoForge","1.21.1"]}]}
                """.formatted(published);
        var result = CurseForgeProject.MITE.findUpdate(json, installed);
        assertEquals(newer, result.isPresent());
        result.ifPresent(file -> assertEquals(published, file.version()));
    }

    @Test
    void picksHighestCompatibleFileFromTheInstalledProject() {
        String json = """
                {"data":[
                  {"id":1,"projectId":1783591,"fileName":"modern-ite-0.3.1.jar","gameVersions":["NeoForge","1.21.1"]},
                  {"id":2,"projectId":1783591,"fileName":"MITE-Modern-ITE-0.4.2-PreView1.jar","gameVersions":["NeoForge","1.21.1"]},
                  {"id":3,"projectId":1783591,"fileName":"MITE-Modern-ITE-0.4.1.jar","gameVersions":["NeoForge","1.21.1"]},
                  {"id":4,"projectId":1783591,"fileName":"MITE-Modern-ITE-2.0.jar","gameVersions":["Fabric","1.21.1"]},
                  {"id":5,"projectId":1783591,"fileName":"MITE-Modern-ITE-3.0.jar","gameVersions":["NeoForge","1.21"]},
                  {"id":6,"projectId":1783591,"fileName":"MITE-Modern-ITE-4.0-sources.jar","gameVersions":["NeoForge","1.21.1"]},
                  {"id":7,"projectId":1783573,"fileName":"MITE-Modern-ITE-5.0.jar","gameVersions":["NeoForge","1.21.1"]}
                ]}
                """;
        var update = CurseForgeProject.ITE.findUpdate(json, "0.3.1").orElseThrow();
        assertEquals("0.4.2-PreView1", update.version());
        assertEquals("https://www.curseforge.com/minecraft/mc-mods/mite-modern-ite/files/2", update.url());
        assertTrue(CurseForgeProject.MITE.findUpdate(json, "0.3.1").isEmpty());
    }
}
