package com.fireway.backend.modules.routing.application;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LLM 설명을 화면에 내보내기 전 결정적 검사. 하나라도 걸리면 위반 코드를 돌려주고 호출자는 규칙 기반 설명을 쓴다.
 * 판단(통과 여부)은 이미 끝났다 — LLM 이 그와 다른 말을 하거나, 없는 숫자·확률·링크를 만들면 내보내지 않는다.
 */
public final class ExplanationGuard {

    static final int MAX_CHARS = 300;
    static final String NOT_RECOMMENDED = "진입 경로로 추천하지 않습니다";
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final Pattern URL = Pattern.compile("(?i)https?://|www\\.");

    private ExplanationGuard() { }

    /** @return null 이면 통과, 아니면 위반 코드 */
    public static String violation(String text, RouteFacts facts) {
        if (text == null || text.isBlank()) return "EMPTY";
        if (text.length() > MAX_CHARS) return "TOO_LONG";
        if (URL.matcher(text).find()) return "URL";
        if (text.contains("%") || text.contains("확률")) return "PROBABILITY";
        if (!facts.passableForVehicle() && !text.contains(NOT_RECOMMENDED)) return "MISSING_NOT_RECOMMENDED";
        if (facts.passableForVehicle() && (text.contains("통과 불가") || text.contains("추천하지 않"))) {
            return "CONTRADICTS_PASSABLE";
        }
        Set<BigDecimal> allowed = allowedNumbers(facts);
        Matcher m = NUMBER.matcher(text);
        while (m.find()) {
            if (!allowed.contains(normalize(m.group()))) return "INVENTED_NUMBER";
        }
        return null;
    }

    private static Set<BigDecimal> allowedNumbers(RouteFacts f) {
        Set<BigDecimal> s = new HashSet<>();
        for (Number n : new Number[]{f.rank(), f.etaSec(), f.etaMin(), f.goldenTimeSec(), f.goldenTimeMin(),
                f.unlockedByCctvCount(), f.vehicleWidthM(), f.blockingReasons().size()}) {
            s.add(normalize(n.toString()));
        }
        // 차량 이름(예: 소형펌프차 3.5)·사유 문자열 안의 숫자는 데이터에 있던 값이다.
        String data = f.vehicleName() + " " + String.join(" ", f.blockingReasons());
        Matcher m = NUMBER.matcher(data);
        while (m.find()) s.add(normalize(m.group()));
        return s;
    }

    private static BigDecimal normalize(String n) {
        return new BigDecimal(n).stripTrailingZeros();
    }
}
