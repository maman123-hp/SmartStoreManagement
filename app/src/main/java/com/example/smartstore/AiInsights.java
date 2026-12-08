package com.example.smartstore;

import java.util.*;

/**
 * On-device baseline insights: deterministic, explainable estimates from recorded sales.
 * For learned forecasting, replace/augment this with a secured Cloud Function calling an AI API.
 */
public final class AiInsights {
    private AiInsights() {}
    public static String forecast(List<Map<String,Object>> sales, List<StoreModels.Product> products) {
        Map<String,Double> sold=new HashMap<>();
        for(Map<String,Object> s:sales) {
            Object name=s.get("productName"), q=s.get("quantity");
            if(name!=null && q instanceof Number) sold.put(name.toString(),sold.getOrDefault(name.toString(),0d)+((Number)q).doubleValue());
        }
        if(sold.isEmpty()) return "Not enough sales history yet. Record sales to build a forecast.";
        StringBuilder out=new StringBuilder("Demand signals (based on all recorded sales):\n");
        for(StoreModels.Product p:products) {
            double total=sold.getOrDefault(p.name,0d);
            double daily=total/30.0;
            long suggested=(long)Math.ceil(daily*14-p.quantity);
            if(total>0) out.append("• ").append(p.name).append(": about ").append(String.format(Locale.getDefault(),"%.1f",daily))
                .append(" units/day; consider ordering ").append(Math.max(0,suggested)).append(" units for a 14-day buffer.\n");
        }
        return out.toString();
    }
    public static String categorize(String name) {
        String n=name==null?"":name.toLowerCase(Locale.ROOT);
        if(matches(n,"milk","cheese","bread","rice","flour","sugar","oil","food","snack")) return "Groceries";
        if(matches(n,"soap","shampoo","toothpaste","detergent","cleaner")) return "Household";
        if(matches(n,"shirt","trouser","shoe","dress","clothing")) return "Clothing";
        if(matches(n,"phone","charger","cable","earphone","computer")) return "Electronics";
        if(matches(n,"medicine","tablet","vitamin")) return "Health";
        return "General";
    }
    private static boolean matches(String value,String... words) { for(String w:words) if(value.contains(w)) return true; return false; }
}
