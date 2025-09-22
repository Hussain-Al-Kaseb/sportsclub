package persistence;

import entities.Member;
import exceptions.DatabaseException;
import exceptions.IllegalInputException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

//Uncomment the line below, to temporarily disable this test
//@Disabled
class MemberMapperTest {

    private final static String USER = "postgres";
    private final static String PASSWORD = "postgres";
    private final static String URL = "jdbc:postgresql://localhost:5432/sportsclub?currentSchema=test";

    private static Database db;
    private static MemberMapper memberMapper;

    @BeforeAll
    public static void setUpClass() {
        try {
            db = new Database(USER, PASSWORD, URL);
            memberMapper = new MemberMapper(db);
            try (Connection testConnection = db.connect())
            {
                try (Statement stmt = testConnection.createStatement())
                {
                    // The test schema is already created, so we only need to delete/create test tables
                    stmt.execute("DROP TABLE IF EXISTS test.registration");
                    stmt.execute("DROP TABLE IF EXISTS test.team");
                    stmt.execute("DROP TABLE IF EXISTS test.sport");
                    stmt.execute("DROP TABLE IF EXISTS test.member");
                    stmt.execute("DROP TABLE IF EXISTS test.zip");

                    stmt.execute("DROP SEQUENCE IF EXISTS test.member_member_id_seq CASCADE;");
                    stmt.execute("DROP SEQUENCE IF EXISTS test.sport_sport_id_seq CASCADE;");

                    // Create tables as copy of original public schema structure
                    stmt.execute("CREATE TABLE test.zip AS (SELECT * from public.zip) WITH NO DATA");
                    stmt.execute("CREATE TABLE test.sport AS (SELECT * from public.sport) WITH NO DATA");
                    stmt.execute("CREATE TABLE test.team AS (SELECT * from public.team) WITH NO DATA");
                    stmt.execute("CREATE TABLE test.member AS (SELECT * from public.member) WITH NO DATA");
                    stmt.execute("CREATE TABLE test.registration AS (SELECT * from public.registration) WITH NO DATA");

                    // Create sequences for auto generating id's for members and sports
                    stmt.execute("CREATE SEQUENCE test.member_member_id_seq");
                    stmt.execute("ALTER TABLE test.member ALTER COLUMN member_id SET DEFAULT nextval('test.member_member_id_seq')");
                    stmt.execute("CREATE SEQUENCE test.sport_sport_id_seq");
                    stmt.execute("ALTER TABLE test.sport ALTER COLUMN sport_id SET DEFAULT nextval('test.sport_sport_id_seq')");
                }
            }
            catch (SQLException throwables)
            {
                System.out.println(throwables.getMessage());
                fail("Database connection failed");
            }

        } catch (ClassNotFoundException e) {
            e.printStackTrace();
        }
    }

    @BeforeEach
    void setUp() {
        //først connecter den til min database
        try (Connection testConnection = db.connect()) {
            //her før min kode lov til at ændre i databasen
            try (Statement stmt = testConnection.createStatement() ) {
                // Remove all rows from all tables
                //her sletter vi data fra tablen ved brug at stmt
                stmt.execute("DELETE FROM test.registration");
                stmt.execute("DELETE FROM test.team");
                stmt.execute("DELETE FROM test.sport");
                stmt.execute("DELETE FROM test.member");
                stmt.execute("DELETE FROM test.zip");

                // Reset the sequence number
                // Her nustiller vi primærnøglen. Dette gør vi for at vi nemmer kan teste vores data,
                // da vi ved at den starter fx fra 1 og ikke fortsætter fra tidligere primærnøgle.
                stmt.execute("SELECT setval('test.member_member_id_seq', 1)");

                // Insert rows
                // her indsætter vi data i test.zip og test.member
                stmt.execute("INSERT INTO test.zip VALUES " +
                        "(3700, 'Rønne'), (3730, 'Nexø'), (3740, 'Svanneke'), " +
                        "(3760, 'Gudhjem'), (3770, 'Allinge'), (3782, 'Klemmensker')");

                stmt.execute("INSERT INTO test.member (member_id, name, address, zip, gender, year) VALUES " +
                        "(1, 'Hans Sørensen', 'Agernvej 3', 3700, 'm', 2000), " +
                        "(2, 'Jens Kofoed', 'Agrevej 5', 3700, 'm', 2001), " +
                        "(3, 'Peter Hansen', 'Ahlegårdsvejen 7', 3700, 'm', 2002)");

                // Set sequence to continue from the largest member_id
                // her forsætter vi fra vores højste member_id (linje 101).
                stmt.execute("SELECT setval('test.member_member_id_seq', COALESCE((SELECT MAX(member_id)+1 FROM test.member), 1), false)");
            }
        } catch (SQLException throwables) {
            fail("Database connection failed");
        }
    }

    /*
    1. Hvad gør den?: Her tester vi er der er forbindelse til databasen
    2. hvorfor?: grunden til vi tester forbindelsen, er fordi hvis den fejler, så fejler alt andet også.
    3. Hvordan kan vi få den til at fejle?: Ved at ændre ved login credentials
     */
    @Test
    void testConnection() throws SQLException {
            assertNotNull(db.connect());
    }
    /*
    1. Hvad gør den?: Denne test tester at vores member tabel inholder data ved hjælp af assertEquals().
    assertEquals: Denne metode tager to argumenter. Det ene er hvad forventer vi, og den anden er sandheden.
    2. Hvorfor?: vi vil gerne tjekke at getAllMembers() metoden virker korrekt.
    3. Hvordan kan vi få den til at fejle?: vi kan ændre i hvilken som helst parameter for at få den til at fejle.
     */
    @Test
    void getAllMembers() throws DatabaseException {
        List<Member> members = memberMapper.getAllMembers();
        assertEquals(3, members.size());
        assertEquals(members.get(0), new Member(1,"Hans Sørensen", "Agernvej 3",3700, "Rønne","m",2000));
        assertEquals(members.get(1), new Member(2, "Jens Kofoed","Agrevej 5",3700,"Rønne","m",2001));
        assertEquals(members.get(2), new Member(3, "Peter Hansen","Ahlegårdsvejen 7",3700,"Rønne","m",2002));
    }
    /*
    1. Hvad gør den?: den tester at det ID skriver ind, er det samme some det vi får tilbage når vi kører metoden.
    2. hvorfor?: Her tester vi at getMemberById() virker korrekt.
    3. Hvordan kan vi få den til at fejle?: ved at ændre på hvilken som helst parameter.
     */
    @Test
    void getMemberById() throws DatabaseException {
        assertEquals(new Member(3, "Peter Hansen","Ahlegårdsvejen 7",3700,"Rønne","m",2002), memberMapper.getMemberById(3));
    }
    /*
    1. Hvad gør den?: den sletter en member ved brug af deleteMember metoden, og bruger memberId argument
    2. hvorfor?: for at teste deleteMember() metoden virker.
    3. Hvordan kan vi få den til at fejle?: ved at ændre memberId til et tal som ikke findes i databasen.
     */
    @Test
    void deleteMember() throws DatabaseException {
        assertTrue(memberMapper.deleteMember(2));
        assertEquals(2, memberMapper.getAllMembers().size());
    }
    /*
    1. Hvad gør den?: den tilføjer en ny member
    2. hvorfor?: tester at hvis insertMember() metoden virker, så vi kan tilføje data i databasen.
    3. Hvordan kan vi få den til at fejle?: ved at ændre member id til et tal der allerede findes i databasen.
     */
    @Test
    void insertMember() throws DatabaseException, IllegalInputException {
        Member m1 = memberMapper.insertMember(new Member("Jon Snow","Wintherfell 3", 3760, "Gudhjem", "m", 1992));
        assertNotNull(m1);
        assertEquals(4, memberMapper.getAllMembers().size());
        assertEquals(m1, memberMapper.getMemberById(4));
    }
    /*
    1. Hvad gør den?: Updatere memberernes data. uden at tilføje en ny member
    2. hvorfor?: så vi har mulighed for at ændre data.
    3. Hvordan kan vi få den til at fejle?: at ændre vores expected year så det ikke stemmer overens med det år vi skrev ind som argument.
     */
    @Test
    void updateMember() throws DatabaseException {
        boolean result = memberMapper.updateMember(new Member(2, "Jens Kofoed","Agrevej 5",3760,"Gudhjem","m",1999));
        assertTrue(result);
        Member m1 = memberMapper.getMemberById(2);
        assertEquals(1999,m1.getYear());
        assertEquals(3, memberMapper.getAllMembers().size());
    }

    @Test
    void deleteTwoMembers() throws DatabaseException {
        assertTrue(memberMapper.deleteMember(2));
        assertTrue(memberMapper.deleteMember(1));
        assertEquals(1, memberMapper.getAllMembers().size());
    }
    @Test
    void deleteMemberUnknownId() throws DatabaseException {
        assertThrows(DatabaseException.class, () -> memberMapper.deleteMember(12312));
    }

    @Test
    void insertIllegalMember() throws IllegalInputException {
        assertThrows(IllegalInputException.class, () -> memberMapper.insertMember(new Member("Jon Snow","Wintherfell 3", 3760, "Gudhjem", "x", 1992)));
    }

}
