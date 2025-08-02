package models

//for searchable functionality
trait Searchable[T] {
  def search(items: List[T], criteria: String): List[T]
  def filter(items: List[T], predicate: T => Boolean): List[T] = items.filter(predicate)
}

abstract class Food()
