package com.ayragram;

/** Offline tests. Compile alongside AyraRules.java and run with java -ea. */
public final class AyraRulesTest {
    public static void main(String[] args) {
        if (!AyraRulesTest.class.desiredAssertionStatus()) throw new IllegalStateException("Run with -ea");
        long account = 5000000001L;
        long group = -4000000001L;
        assert AyraRules.inScope(account, account, group, group, 0, 123, 1);
        assert AyraRules.inScope(account, account, group, group, 1, 1, 1);
        assert AyraRules.inScope(account, account, group, group, 123, 123, 1);
        assert !AyraRules.inScope(account, account+1, group, group, 0, 0, 1);
        assert !AyraRules.inScope(account, 0, group, group, 0, 0, 1);
        assert !AyraRules.inScope(account, account, group, group+1, 0, 0, 1);
        assert !AyraRules.inScope(account, account, group, group, 123, 124, 1);
        assert !AyraRules.inScope(account, account, group, group, 123, 0, 1);
        assert !AyraRules.inScope(account, account, group, group, -1, -1, 1);
        assert !AyraRules.inScope(account, account, account, account, 0, 0, 1);
        assert !AyraRules.inScope(account, account, group, group, 0, 0, 0);
        assert !AyraRules.inScope(0, 0, group, group, 0, 0, 1);
        assert AyraRules.shouldNotify(7425,7424,0,0);
        assert AyraRules.shouldNotify(7426,7424,7425,7425);
        assert !AyraRules.shouldNotify(7424,7424,0,0);
        assert !AyraRules.shouldNotify(7423,7424,0,0);
        assert !AyraRules.shouldNotify(7425,7424,7425,0);
        assert !AyraRules.shouldNotify(7425,7424,0,7425);
        assert !AyraRules.shouldNotify(7425,0,0,0);
        int mb = 1024 * 1024;
        assert AyraRules.downloadWindow(true, 2*mb) == 16*mb;
        assert AyraRules.downloadWindow(false, 2*mb) == 2*mb;
        assert AyraRules.downloadWindow(false, 16*mb) == 16*mb;
        assert AyraRules.downloadWindow(true, 16*mb) == 16*mb;
        assert AyraRules.uploadWindowKB(true, 8192) == 16384;
        assert AyraRules.uploadWindowKB(false, 8192) == 8192;
        assert AyraRules.uploadWindowKB(false, 32) == 32;
        assert AyraRules.connections(true, 2, 8) == 8;
        assert AyraRules.connections(false, 2, 8) == 2;
        assert AyraRules.connections(true, 4, 8) == 8;
        assert AyraRules.connections(false, 4, 8) == 4;
        assert AyraRules.connections(false, 8, 8) == 8;
        System.out.println("Passed 12 message scope, 7 update notification and 12 transfer assertions");
    }
}
