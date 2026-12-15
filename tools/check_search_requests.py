from pathlib import Path
import subprocess,tempfile
src=Path(__file__).resolve().parents[1].joinpath('app/src/main/java/io/github/lumixlut/search/SearchActivity.java').read_text(encoding='utf8')
state=src[src.index('    private long requestVersion;'):src.index('    @Override',src.index('    private long requestVersion;'))]
for line in ['supersedeQuery();','ui.removeCallbacksAndMessages(null);','if (!isCurrentQuery(version)) return;','if (isCurrentQuery(version)) render(q, g);']:
    assert line in src, line
with tempfile.TemporaryDirectory() as tmp:
    check=Path(tmp,'Check.java')
    check.write_text('''import java.util.concurrent.*;
class Check {
    private boolean finishing, destroyed;
    boolean isFinishing() { return finishing; }
    boolean isDestroyed() { return destroyed; }
'''+state+'''
    public static void main(String[] args) {
        Check activity = new Check();
        long suggestA = activity.supersedeQuery();
        activity.pendingQuery = new FutureTask<>(() -> null);
        Future<?> queuedSuggestion = activity.pendingQuery;
        long submitA = activity.supersedeQuery();
        if (activity.isCurrentQuery(suggestA) || !queuedSuggestion.isCancelled()
                || !activity.isCurrentQuery(submitA)) throw new AssertionError("Submit vs suggestions");
        long suggestB = activity.supersedeQuery();
        long secondA = activity.supersedeQuery();
        if (activity.isCurrentQuery(submitA) || activity.isCurrentQuery(suggestB)
                || !activity.isCurrentQuery(secondA)) throw new AssertionError("A-B-A");
        activity.supersedeQuery();
        if (activity.isCurrentQuery(secondA)) throw new AssertionError("Cleared input");
        long current = activity.supersedeQuery();
        activity.finishing = true;
        if (activity.isCurrentQuery(current)) throw new AssertionError("Finishing");
        activity.finishing = false;
        activity.destroyed = true;
        if (activity.isCurrentQuery(current)) throw new AssertionError("Destroyed");
        System.out.println("PASS submit, A-B-A, clear, finish, destroy");
    }
}
''',encoding='utf8')
    subprocess.run(['java','-Dfile.encoding=UTF-8',str(check)],check=True)
