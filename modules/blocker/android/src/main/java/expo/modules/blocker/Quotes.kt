package expo.modules.blocker

import kotlin.random.Random

/** Quotes for the block screen. A quote without an author is our own line. */
internal object Quotes {
  class Quote(val text: String, val author: String?)

  private val all = listOf(
    Quote("You blocked this for a reason. Trust the person who did.", null),
    Quote("This will still be here later. This moment won't.", null),
    Quote("It is not that we have a short time to live, but that we waste a lot of it.", "Seneca"),
    Quote("Lost time is never found again.", "Benjamin Franklin"),
    Quote("Well done is better than well said.", "Benjamin Franklin"),
    Quote("How we spend our days is, of course, how we spend our lives.", "Annie Dillard"),
    Quote("Waste no more time arguing about what a good man should be. Be one.", "Marcus Aurelius"),
    Quote("The impediment to action advances action. What stands in the way becomes the way.", "Marcus Aurelius"),
    Quote("First say to yourself what you would be; and then do what you have to do.", "Epictetus"),
    Quote("No man is free who is not master of himself.", "Epictetus"),
    Quote("Until we can manage time, we can manage nothing else.", "Peter Drucker"),
    Quote("Focus is saying no to the thing right in front of you.", null),
    Quote("Either you run the day or the day runs you.", "Jim Rohn"),
    Quote("Nothing will work unless you do.", "Maya Angelou"),
    Quote("Wherever you are, be all there.", "Jim Elliot"),
    Quote("Don't watch the clock; do what it does. Keep going.", "Sam Levenson"),
    Quote("Starve your distractions, feed your focus.", null),
    Quote("One hour of focus beats a day of scrolling.", null),
    Quote("Close this, and do the thing you opened your phone to avoid.", null),
    Quote("Small choices like this one add up to the person you become.", null)
  )

  fun random(): Quote = all[Random.nextInt(all.size)]
}
