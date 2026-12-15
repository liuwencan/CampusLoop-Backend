package cn.lwccxy.campusloop.business.chat.websocket;

/** 服务端WebSocket帧；requestId仅用于请求应答关联，推送帧为空。 */
public record ChatFrame(String type, String requestId, Object data, String errorCode, String message) {
    public static ChatFrame of(String type, Object data) {
        return new ChatFrame(type, null, data, null, null);
    }
    public static ChatFrame reply(String type, String requestId, Object data) {
        return new ChatFrame(type, requestId, data, null, null);
    }
    public static ChatFrame error(String requestId, String code, String message) {
        return new ChatFrame("ERROR", requestId, null, code, message);
    }
}
