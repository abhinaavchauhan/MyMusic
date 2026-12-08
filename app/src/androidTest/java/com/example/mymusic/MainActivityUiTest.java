package com.example.mymusic;

import androidx.test.ext.junit.rules.ActivityScenarioRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;

@RunWith(AndroidJUnit4.class)
public class MainActivityUiTest {

    @Rule
    public ActivityScenarioRule<MainActivity> activityRule = new ActivityScenarioRule<>(MainActivity.class);

    @Test
    public void bottomNavigation_switchesAcrossAllTabs() {
        onView(withId(R.id.bottom_navigation)).check(matches(isDisplayed()));

        onView(withId(R.id.navigation_search)).perform(click());
        onView(withId(R.id.edit_search_query)).check(matches(isDisplayed()));

        onView(withId(R.id.navigation_library)).perform(click());
        onView(withId(R.id.library_tabs)).check(matches(isDisplayed()));

        onView(withId(R.id.navigation_settings)).perform(click());
        onView(withId(R.id.radio_group_theme)).check(matches(isDisplayed()));

        onView(withId(R.id.navigation_home)).perform(click());
        onView(withId(R.id.featured_banner_card)).check(matches(isDisplayed()));
    }
}
