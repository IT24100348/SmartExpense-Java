package com.smartexpense;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class FinanceTest {
 @Test void exactMoney(){assertEquals(12345,FinanceController.cents("123.45"));}
 @Test void rejectsInvalidMoney(){assertThrows(ArithmeticException.class,()->FinanceController.cents("1.234"));assertThrows(IllegalArgumentException.class,()->FinanceController.cents("-1"));}
 @Test void csvSafety(){assertEquals("\"'=1+1\"",FinanceController.csv("=1+1"));}
}
