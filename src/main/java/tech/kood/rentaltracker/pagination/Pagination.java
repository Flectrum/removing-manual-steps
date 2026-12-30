package tech.kood.rentaltracker.pagination;

import java.util.List;

public class Pagination<T> {

    public List<T> listOfFiveEntities(List<T> entities, int index) {
        if (entities.size() > index + 5) {
            return entities.subList(index, index + 5);
        } else {
            return entities.subList(index, entities.size());
        }
    }

    public boolean hasNext(int listSize, int index) {
        return listSize > index + 5;
    }

    public boolean hasPrev(int index) {
        return index > 0;
    }
}
