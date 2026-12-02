package com.example.utils;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
/** 保留常用富文本，移除脚本、事件属性、样式及危险协议。相对资源URL保留供本站图片使用。 */
public final class SafeHtml {
    private SafeHtml(){}
    public static String clean(String value){
        if(value==null)return null;
        return Jsoup.clean(value,"https://local.invalid/",Safelist.relaxed().preserveRelativeLinks(true));
    }
}
