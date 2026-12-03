// Synthetic testing only, DO NOT execute. Used to verify Semgrep Java source checks.
import java.sql.Statement;
import java.sql.SQLException;
public class P10SemgrepFixture {
    public void dynamicSql(Statement statement,String untrustedId) throws SQLException {
        statement.executeQuery("select * from demo where id=" + untrustedId);
    }
    public void commandExec(String untrustedCommand)throws java.io.IOException{
        Runtime.getRuntime().exec(untrustedCommand);
    }
}
