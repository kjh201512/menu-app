package com.menuapp.restaurant;

import com.menuapp.profile.Category;
import java.util.List;
import java.util.Map;

public final class KakaoCategoryMapper {

    private static final List<Map.Entry<Category, List<String>>> RULES = List.of(
            Map.entry(Category.CHICKEN, List.of("치킨", "닭강정")),
            Map.entry(Category.PIZZA, List.of("피자")),
            Map.entry(Category.SALAD, List.of("샐러드")),
            Map.entry(Category.JAPANESE, List.of("일식", "초밥", "스시", "돈까스", "돈카츠", "라멘", "우동", "참치회")),
            Map.entry(Category.CHINESE, List.of("중식", "중국요리", "중화요리", "마라")),
            Map.entry(Category.ASIAN, List.of("아시아음식", "베트남", "태국", "인도음식", "쌀국수", "동남아")),
            Map.entry(Category.SNACK, List.of("분식", "김밥", "떡볶이")),
            Map.entry(Category.WESTERN, List.of("양식", "패스트푸드", "햄버거", "이탈리안", "파스타", "스테이크", "멕시칸")),
            Map.entry(Category.KOREAN, List.of("한식")));

    private KakaoCategoryMapper() {}

    public static Category map(String kakaoCategoryName) {
        String name = kakaoCategoryName == null ? "" : kakaoCategoryName.replace(" ", "");
        for (Map.Entry<Category, List<String>> rule : RULES) {
            for (String keyword : rule.getValue()) {
                if (name.contains(keyword)) return rule.getKey();
            }
        }
        return Category.KOREAN;
    }
}
