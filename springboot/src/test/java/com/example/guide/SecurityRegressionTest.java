package com.example.guide;
import com.example.utils.Passwords;
import com.example.utils.SafeHtml;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SecurityRegressionTest {
 @Test void passwordHashesUseIndependentSaltsAndRejectWrongPasswords(){
  String a=Passwords.hash("SecurePassword@2026"),b=Passwords.hash("SecurePassword@2026");
  assertTrue(Passwords.encoded(a));assertNotEquals(a,b);assertFalse(a.contains("SecurePassword"));
  assertTrue(Passwords.matches("SecurePassword@2026",a));assertFalse(Passwords.matches("WrongPassword",a));
 }
 @Test void stripsExecutableMarkupAndKeepsRichText(){
  String clean=SafeHtml.clean("<p><strong>说明</strong></p><img src=\"https://example.com/a.png\" onerror=\"alert(1)\"><svg onload=\"alert(2)\"></svg><script>alert(3)</script><a href=\"javascript:alert(4)\">链接</a>");
  assertFalse(clean.contains("onerror"));assertFalse(clean.contains("onload"));assertFalse(clean.contains("<script"));assertFalse(clean.contains("javascript:"));
  assertTrue(clean.contains("<strong>说明</strong>"));assertTrue(clean.contains("https://example.com/a.png"));
 }
 @Test void cleansOlderStoredEntitiesAtTheOutputBoundary(){
  com.example.entity.Posts post=new com.example.entity.Posts();post.setContent("<img src=\"/files/image.png\" onerror=\"alert(1)\">");
  assertFalse(post.getContent().contains("onerror"));assertTrue(post.getContent().contains("/files/image.png"));
 }
}
