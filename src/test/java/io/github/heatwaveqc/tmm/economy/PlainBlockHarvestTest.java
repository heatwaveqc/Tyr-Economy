package io.github.heatwaveqc.tmm.economy;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlainBlockHarvestTest {
    private static boolean proves(String pool, String entry) {
        return PlainBlockHarvest.proves(JsonParser.parseString(
            "{\"type\":\"minecraft:block\",\"pools\":[{" + pool
                + ",\"entries\":[" + entry + "]}]}").getAsJsonObject(), "test:block");
    }
    private static final String ITEM = "{\"type\":\"minecraft:item\",\"name\":\"test:block\"}";
    @Test void ordinaryOneItemDrop() {
        assertTrue(proves("\"rolls\":1,\"bonus_rolls\":0,\"conditions\":[{\"condition\":\"minecraft:survives_explosion\"}]",ITEM));
    }
    @Test void rejectsWrongItemMultipleRollsAndVariableYield() {
        assertFalse(proves("\"rolls\":2",ITEM));
        assertFalse(proves("\"rolls\":1,\"bonus_rolls\":1",ITEM));
        assertFalse(proves("\"rolls\":1",ITEM.replace("test:block","test:other")));
        assertFalse(proves("\"rolls\":1",ITEM.substring(0,ITEM.length()-1)+",\"functions\":[]}"));
    }
    @Test void knownSilkTouchAndUnknownConditions() {
        String silk = "\"rolls\":1,\"conditions\":[{\"condition\":\"minecraft:match_tool\",\"predicate\":{\"predicates\":{\"minecraft:enchantments\":[{\"enchantments\":\"minecraft:silk_touch\",\"levels\":{\"min\":1}}]}}}]";
        assertTrue(proves(silk,ITEM));
        assertFalse(proves(silk.replace("silk_touch","fortune"),ITEM));
        assertFalse(proves("\"rolls\":1,\"conditions\":[{\"condition\":\"minecraft:random_chance\",\"chance\":0.1}]",ITEM));
    }
}
