package com.example.guide;
import com.example.exception.CustomException;
/** 可向买家展示并要求澄清的条件冲突。 */
public class DemandConflictException extends CustomException {
    public DemandConflictException(String message) { super("400", message); }
}
