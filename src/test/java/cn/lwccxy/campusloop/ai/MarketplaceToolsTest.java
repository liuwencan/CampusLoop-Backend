package cn.lwccxy.campusloop.ai;

import cn.lwccxy.campusloop.business.category.domain.vo.CategoryVO;
import cn.lwccxy.campusloop.business.category.service.CategoryService;
import cn.lwccxy.campusloop.business.item.domain.vo.ItemDetailVO;
import cn.lwccxy.campusloop.business.item.service.ItemService;
import cn.lwccxy.campusloop.common.exception.BizException;
import com.fasterxml.jackson.databind.*;
import io.agentscope.core.message.*;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MarketplaceToolsTest {
    private ItemService items;
    private CategoryService categories;
    private MarketplaceTools tools;
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();

    @BeforeEach void setup() {
        items = mock(ItemService.class);
        categories = mock(CategoryService.class);
        tools = new MarketplaceTools(items, categories, json);
    }

    private JsonNode data(ToolResultBlock result) throws Exception {
        return json.readTree(((TextBlock) result.getOutput().get(0)).getText());
    }

    @Test void rejectsInvalidSearchConstraintsBeforeQueryingBusinessService() throws Exception {
        var result = tools.search("显示器", new BigDecimal("500"), new BigDecimal("100"), null, null, null, null, 1);
        assertEquals("INVALID_ARGUMENT", data(result).path("code").asText());
        verifyNoInteractions(items);
    }

    @Test void draftKeepsUnknownFieldsEmptyAndNeverPublishes() throws Exception {
        when(categories.publicCategories()).thenReturn(List.of(CategoryVO.builder().id(2L).name("生活用品").build()));
        JsonNode result = data(tools.draft("台灯", "使用两年", 2L, new BigDecimal("30"), null, null));
        assertFalse(result.path("published").asBoolean());
        assertTrue(result.path("draft").path("conditionLevel").isNull());
        assertTrue(result.path("missingFields").toString().contains("conditionLevel"));
        assertTrue(result.path("draft").path("imageUrls").isEmpty());
        verifyNoInteractions(items);
    }

    @Test void comparisonRetainsRequestedOrderAndHidesUnavailableDetails() throws Exception {
        when(items.publicDetail(20)).thenReturn(ItemDetailVO.builder().id(20L).title("显示器").build());
        when(items.publicDetail(30)).thenThrow(new BizException("RESOURCE_NOT_FOUND", "商品不存在"));
        JsonNode result = data(tools.compare(List.of(30L, 20L)));
        assertEquals(30, result.path("items").get(0).path("id").asLong());
        assertFalse(result.path("items").get(0).path("available").asBoolean());
        assertFalse(result.path("items").get(0).has("item"));
        assertEquals(20, result.path("items").get(1).path("item").path("id").asLong());
    }

    @Test void infrastructureFailureDoesNotLeakExceptionDetailsToModel() throws Exception {
        when(items.publicDetail(20)).thenThrow(new IllegalStateException("jdbc password sensitive"));
        String result = data(tools.detail(20)).toString();
        assertTrue(result.contains("DEPENDENCY_UNAVAILABLE"));
        assertFalse(result.contains("password"));
    }

    @Test void clarificationReturnsStructuredQuestion() throws Exception {
        JsonNode result = data(new cn.lwccxy.campusloop.ai.tool.AskUserTool()
                .askUser("有损坏吗？", List.of("没有", "有")));
        assertEquals("ask", result.path("type").asText());
        assertEquals(2, result.path("options").size());
    }
}
