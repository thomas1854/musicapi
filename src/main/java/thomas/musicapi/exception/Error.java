package thomas.musicapi.exception;

import java.util.Map;

public record Error(ErrorCode code, String message, Map<String, String> fields) {
}
