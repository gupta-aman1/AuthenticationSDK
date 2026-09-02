package com.example.jmd.tdd.viewmodel

import com.example.jmd.MainDispatcherRule
import com.example.jmd.tdd.UiState
import com.example.jmd.tdd.repository.UserRepository
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okio.IOException
import org.junit.After
import org.junit.Assert
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class UserViewModelWithStateTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var viewModel: UserViewModelWithState
    private lateinit var repository: UserRepository

    @Before
    fun setUp() {
        repository = mockk<UserRepository>()
        viewModel = UserViewModelWithState(repository)
    }

    val fakeUsers = listOf(
        "Aman",
        "Rahul",
        "Mohit"
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun checkUserExist_orNot()
    {

        runTest {
            coEvery { repository.getUsers() } returns fakeUsers


            viewModel.loadUsers()

            advanceUntilIdle()


            Assert.assertEquals(UiState.Success(listOf("Aman","Rahul","Mohit")), viewModel.state.value)

            coVerify(exactly =1) { repository.getUsers() }

        }


    }


    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun checkForErrorCase(){

        runTest {

            
            coEvery { repository.getUsers() } throws IOException()

            viewModel.loadUsers()

            advanceUntilIdle()

            //Assert.assertEquals(UiState.Success(listOf("Aman","Rahul","Mohit")), viewModel.state.value)

            Assert.assertTrue(viewModel.state.value is UiState.Error)

            coVerify(exactly =1) { repository.getUsers() }

        }
    }
    @After
    fun tearDown() {
        clearAllMocks()
    }

}