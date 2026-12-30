package tech.kood.rentaltracker.pagination;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
@DisplayName("Pagination tests")
class PaginationTest {
    private Pagination<Integer> pagination;
    private List<Integer> entities;

    @BeforeEach
    void setUp() {
        pagination = new Pagination<>();
        entities = List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
    }

    @Test
    @DisplayName("listOfFiveEntities Should Return First Five Entities")
    void listOfFiveEntitiesShouldReturnFirstFiveEntities(){
       List<Integer> integers =  pagination.listOfFiveEntities(entities, 0);
       assertEquals(List.of(1,2,3,4,5), integers);
    }

    @Test
    @DisplayName("listOfFiveEntities Should Return Next Five Entities")
    void listOfFiveEntitiesShouldReturnNextFiveEntities(){
        List<Integer> integers =  pagination.listOfFiveEntities(entities, 5);
        assertEquals(List.of(6,7,8,9,10), integers);
    }

    @Test
    @DisplayName("listOfFiveEntities Should Return Remaining Entities")
    void listOfFiveEntitiesShouldReturnRemainingEntities(){
        List<Integer> integers =  pagination.listOfFiveEntities(entities, 10);
        assertEquals(List.of(11,12), integers);
    }

    @Test
    @DisplayName("listOfFiveEntities Should Return All Entities If Less Than Five")
    void listOfFiveEntitiesShouldReturnAllEntitiesIfLessThanFive(){
      List<Integer> list = List.of(1,2,3);
      List<Integer> paginatedList = pagination.listOfFiveEntities(list, 0);
      assertEquals(List.of(1,2,3), paginatedList);
    }

    @Test
    void listOfFiveEntitiesShouldReturnExactlyFiveEntities(){
        List<Integer> list = List.of(1,2,3,4,5);
        List<Integer> paginatedList = pagination.listOfFiveEntities(list, 0);
        assertEquals(List.of(1,2,3,4,5), paginatedList);
    }

    @Test
    @DisplayName("listOfFiveEntities Should Return Empty List For Empty Input")
    void listOfFiveEntitiesShouldReturnEmptyListForEmptyInput(){
        List<Integer> list = pagination.listOfFiveEntities(List.of(), 0);
        assertTrue(list.isEmpty());
    }

    @Test
    @DisplayName("hasNext Should Return True If More Than Five Entities Remain")
    void hasNextShouldReturnTrueIfMoreThanFiveEntitiesRemain(){
        assertTrue(pagination.hasNext(entities.size(), 0));
    }

    @Test
    @DisplayName("hasNext Should Return False If Five Or Less Entities Remain")
    void hasNextShouldReturnFalseIfFiveOrLessEntitiesRemain(){
        assertFalse(pagination.hasNext(entities.size(), 10));
    }

    @Test
    void hasNextShouldReturnFalseWhenExactlyFiveEntitiesRemain(){
        List<Integer> integers = List.of(1,2,3,4,5);
        assertFalse(pagination.hasNext(integers.size(), 0));
    }

    @Test
    @DisplayName("hasPrev Should Return True If Index Is Greater Than Zero")
    void hasPrevShouldReturnTrueIfIndexIsGreaterThanZero(){
        assertTrue(pagination.hasPrev(5));
    }

    @Test
    @DisplayName("hasPrev Should Return False On First Page")
    void hasPrevShouldReturnFalseOnFirstPage(){
        assertFalse(pagination.hasPrev(0));
    }
}