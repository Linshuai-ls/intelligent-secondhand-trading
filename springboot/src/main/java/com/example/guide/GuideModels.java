package com.example.guide;

import java.math.BigDecimal;
import java.util.*;

public final class GuideModels {
    private GuideModels() {}
    public static class Demand {
        public String keyword = "";
        public String category = "";
        public String purpose = "";
        public BigDecimal maxPrice;
        public List<Criterion> criteria = new ArrayList<>();
    }
    public static class Criterion {
        public String field;
        public String op = "EQ";
        public String value;
        public boolean required;
        public int weight = 1;
    }
    public static class Fact {
        public String value;
        public Integer sellerId;
        public String updatedAt;
        public String inquiryId;
    }
    public static class Product {
        public Integer id;
        public Integer sellerId;
        public String name;
        public String category;
        public String img;
        public String address;
        public BigDecimal price;
        public int version;
        public String updatedAt;
        public Map<String, Fact> facts = new LinkedHashMap<>();
    }
    public static class Candidate {
        public Product product;
        public double score;
        public List<String> reasons = new ArrayList<>();
        public List<String> missingFields = new ArrayList<>();
    }
    public static class ModelReply {
        public String reply;
        public Demand draft;
    }
}
