package com.local.gamecheckin;
import java.time.*;
import java.util.regex.Pattern;

/** Common validation, preserving each community's supported timestamp formats. */
final class ReceiptDate {
    private static final Pattern STRICT=Pattern.compile("\\d{4}-\\d{2}-\\d{2}(?: \\d{2}:\\d{2}:\\d{2})?");
    private static final Pattern FLEXIBLE=Pattern.compile("\\d{4}[-/]\\d{2}[-/]\\d{2}(?:[ T]\\d{2}:\\d{2}(?::\\d{2})?)?");
    static String day(String text,boolean flexible)throws Exception{
        if(!(flexible?FLEXIBLE:STRICT).matcher(text).matches())return null;
        String normalized=text.replace('/','-').replace(' ','T');
        try{if(normalized.length()==10)LocalDate.parse(normalized);else LocalDateTime.parse(normalized);return normalized.substring(0,10);}catch(DateTimeException invalid){throw new Exception("领取记录日期异常",invalid);}
    }
}
