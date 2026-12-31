import java.nio.file.Files;
import java.nio.file.Path;
import tech.kood.rentaltracker.model.User;
import tech.kood.rentaltracker.infrastructure.DatabaseConnection;
import tech.kood.rentaltracker.repository.impl.UserRepositoryImpl;
import tech.kood.rentaltracker.repository.impl.ItemRepositoryImpl;
import tech.kood.rentaltracker.repository.impl.RentalRepositoryImpl;
import tech.kood.rentaltracker.service.UserService;
import tech.kood.rentaltracker.service.ItemService;


public class SeedDatabase{
    public static void main(String[]args){

        if(Files.exists(Path.of("seeded.db"))){
            System.out.println("Seed database already exists");
            return;
        }
        DatabaseConnection db = new DatabaseConnection("jdbc:sqlite:seeded.db");
    
    try{
        db.connect();
        db.initializeDatabase();

        UserRepositoryImpl repository = new UserRepositoryImpl(db.getConnection());

        UserService userService = new UserService(repository);

        User david = userService.register("david", "Oopsies.norway");
        User alex = userService.register("alex", "Gethimacake");

        ItemRepositoryImpl itemRepository = new ItemRepositoryImpl(db.getConnection());
        RentalRepositoryImpl rentalRepository = new RentalRepositoryImpl(db.getConnection());
        ItemService itemService = new ItemService(itemRepository, rentalRepository);

        itemService.listItem(david, "Bicycle", "This is a strong bicycle", 12);
        itemService.listItem(david, "Computer", "This is a BIG computer", 50);
        itemService.listItem(david, "Rose water bottle", "This is a good bottle", 14553);
        itemService.listItem(alex, "Scooter", "This is sturdy scooter", 52);
        itemService.listItem(alex, "Lamp", "This is a nice lamp", 13);
        itemService.listItem(alex, "Blue small car", "This is a small but strong blue car", 500);

    }finally{
        db.close();
    }

    }

}