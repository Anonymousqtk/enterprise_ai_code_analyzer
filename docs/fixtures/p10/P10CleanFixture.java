// Synthetic demonstration only. Do not compile or run; upload as a P06 file snapshot.
import java.io.FileInputStream;
public class P10CleanFixture {
    public int readSafe() throws Exception {
        try (FileInputStream input = new FileInputStream("not-a-real-file.txt")) {
            return input.read();
        }
    }
    public String queryTemplate() {
        return "select * from accounts where id = ?";
    }
    public int simple(int value) {
        return value + 1;
    }
}
