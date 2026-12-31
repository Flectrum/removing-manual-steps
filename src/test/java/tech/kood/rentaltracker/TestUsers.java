package tech.kood.rentaltracker;
import com.password4j.Password;
import tech.kood.rentaltracker.model.User;

public final class TestUsers {
    private TestUsers(){
    }
        public static final String PASSWORD_HASH =
            Password.hash("testpassword").addRandomSalt(16).withArgon2().getResult();

            User owner = new User("Owner", TestUsers.PASSWORD_HASH);
            User renter = new User("Renter", TestUsers.PASSWORD_HASH);


        }
    
    

