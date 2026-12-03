// Synthetic demonstration only. Do not compile or run; upload as a P06 file snapshot.
import java.util.Map; // expected unused-import signal
import java.io.FileInputStream;
public class P10GoldenFixture {
    private String password = "fixture-only-credential-123"; // fake value; expected secret signal
    public String buildQuery(String accountId) {
        String sql = "select * from accounts where id=" + accountId; // expected SQL signal
        return sql;
    }
    public void useResource() throws Exception {
        FileInputStream stream = new FileInputStream("not-a-real-file.txt");
        System.out.println(stream.available()); // intentionally not closed
    }
    public int branchy(boolean flag) {
        int counter = 0;
        if (flag) counter++;
        if (flag) counter++;
        if (flag) counter++;
        if (flag) counter++;
        if (flag) counter++;
        if (flag) counter++;
        if (flag) counter++;
        if (flag) counter++;
        if (flag) counter++;
        if (flag) counter++;
        return counter;
    }
}
