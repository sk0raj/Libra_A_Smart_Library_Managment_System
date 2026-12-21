package com.libra.service;

import java.util.List;

/** Generic contract for anything that can be searched by a keyword. */
public interface Searchable<T> {
    List<T> search(String keyword);
}
