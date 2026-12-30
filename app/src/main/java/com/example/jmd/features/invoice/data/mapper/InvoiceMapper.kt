package com.example.jmd.features.invoice.data.mapper

import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import com.example.jmd.features.invoice.data.local.entity.ConsigneeEntity
import com.example.jmd.features.invoice.data.local.entity.CustomerEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceChargeEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceEntity
import com.example.jmd.features.invoice.data.local.entity.InvoiceItemEntity
import com.example.jmd.features.invoice.data.local.relation.InvoiceWithFullData
import com.example.jmd.features.invoice.domain.repository.model.AdditionalCharge
import com.example.jmd.features.invoice.domain.repository.model.Consignee
import com.example.jmd.features.invoice.domain.repository.model.CustomerSuggestion
import com.example.jmd.features.invoice.domain.repository.model.Invoice
import com.example.core.model.StateModel
import com.example.jmd.features.invoice.domain.repository.model.InvoiceItem
import com.example.jmd.features.invoice.domain.repository.model.InvoiceStep
import com.example.jmd.features.invoice.presentation.create_bill.state.InvoiceFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.OrderFormState
import com.example.jmd.features.invoice.domain.repository.model.InvoiceRequest
import com.example.jmd.features.invoice.domain.repository.model.ItemRequest
import com.example.jmd.features.invoice.domain.repository.model.Party
import com.example.jmd.features.invoice.presentation.create_bill.state.ConsigneeFormState
import com.example.jmd.features.invoice.presentation.create_bill.state.CustomerFormState
import com.example.jmd.utils.DateFormatter.formatDate

object InvoiceMapper {

    fun toRequest(state: InvoiceFormState): InvoiceRequest {

        /* val list = mutableListOf<InvoiceItem>()
         list.add(InvoiceItem("supply",3,5.0,"NOS","857"))
         list.add(InvoiceItem("supply",3,5.0,"NOS","857"))*/
        return InvoiceRequest(

            invoiceNo = state.order.invoiceNumber ?: "01",
            invoiceDate = formatDate(state.order.invoiceDate),
            lastInvoiceNo = "static",
            lastInvoiceDate = "static",

            buyer = Party(
                name = state.customer.name.toUpperCase(Locale.current),
                address = state.customer.address.toUpperCase(Locale.current),
                gstin = state.customer.gstin.toUpperCase(Locale.current),
                state = state.customer.state?.stateName ?: "",
                stateId = state.customer.state?.stateCode ?: "",
            ),

            consignee = Consignee(
                name = state.customer.consigneeState.Consgineename.toUpperCase(Locale.current),
                address = state.customer.consigneeState.Consigneeaddress.toUpperCase(Locale.current),
                gstin = state.customer.consigneeState.ConsigneeGstin.toUpperCase(Locale.current),
                state = state.customer.consigneeState.Consigneestate?.stateName ?: "",
                sameAsBuyer = state.customer.isSameAsBuyer,
                stateId = state.customer.consigneeState.Consigneestate?.stateCode ?: "",
                phone = state.customer.consigneeState.Consgineephone.trim(),
            ),

            items = state.items.map {
                ItemRequest(
                    description = it.name,
                    hsnCode = it.hsn,
                    quantity = it.qty,
                    unit = it.unit,
                    rate = it.price
                )
            },

            purchaseOrderNo = state.order.poNumber,
            purchaseOrderDate = formatDate(state.order.poDate),
            deliveryChallanNo = state.order.challanNumber,
            deliveryChallanDate = formatDate(state.order.challanDate),
            transportation = state.order.transportation.toUpperCase(Locale.current),
            weightApprox = state.order.weightApprox,
            taxType = "CGST_SGST",
            taxSlab = 18,
            isRoundOffEnabled = state.isRoundOffEnabled,
            roundOffAmount = state.roundOffAmount,
            invoiceTotal = state.total,
            charges = state.charges
        )
    }

    fun toRequestFromDB(state: InvoiceWithFullData): InvoiceRequest {

        /*val list = mutableListOf<InvoiceItem>()
        list.add(InvoiceItem("supply",3,5.0,"NOS","857"))
        list.add(InvoiceItem("supply",3,5.0,"NOS","857"))*/

        return InvoiceRequest(


            invoiceNo = state.invoice.invoiceNumber,
            invoiceDate = formatDate(state.invoice.invoiceDate),
            lastInvoiceNo = "static",
            lastInvoiceDate = "static",

            buyer = Party(
                name = state.customer?.name?.toUpperCase(Locale.current) ?: "",
                address = state.customer?.address?.toUpperCase(Locale.current) ?: "",
                gstin = state.customer?.gstin?.toUpperCase(Locale.current) ?: "",
                state = state.customer?.stateName ?: "",
                stateId = state.customer?.stateId ?: "",
            ),

            consignee = Consignee(
                name = state.consignee?.name?.toUpperCase(Locale.current) ?: "",
                address = state.consignee?.address?.toUpperCase(Locale.current) ?: "",
                gstin = state.consignee?.gstin?.toUpperCase(Locale.current) ?: "",
                state = state.consignee?.stateName ?: "",
                sameAsBuyer = true,
                stateId = state.consignee?.stateId ?: "",
                phone = state.consignee?.phone?.trim() ?: ""
            ),

            items = state.items.map {
                ItemRequest(
                    description = it.name,
                    hsnCode = it.hsn,
                    quantity = it.qty,
                    unit = it.unit,
                    rate = it.price
                )
            },

            purchaseOrderNo = state.invoice.poNumber,
            purchaseOrderDate = formatDate(state.invoice.poDate),
            deliveryChallanNo = state.invoice.challanNumber,
            deliveryChallanDate = formatDate(state.invoice.challanDate),
            transportation = state.invoice.transportation.toUpperCase(Locale.current),
            weightApprox = state.invoice.weightApprox,
            taxType = state.invoice.taxType,
            taxSlab = state.invoice.selectedTax,
            isRoundOffEnabled = state.invoice.isRoundOffEnabled,
            roundOffAmount = state.invoice.roundOffAmount,
            invoiceTotal = state.invoice.total,
            charges = state.charges.map { it.toDomain() }
        )
    }



    /**
     * Edit flow: saved invoice ko wapas form state me bhar dete hain.
     * State dropdown ke liye saved stateId ko current [stateList] se match
     * karte hain, aur na milne par saved naam se hi StateModel bana lete hain.
     */
    fun toFormState(
        data: InvoiceWithFullData,
        stateList: List<StateModel>
    ): InvoiceFormState {

        val buyerState = stateList.resolveState(
            data.customer?.stateId,
            data.customer?.stateName
        )

        val consigneeState = stateList.resolveState(
            data.consignee?.stateId,
            data.consignee?.stateName
        )

        val consignee = ConsigneeFormState(
            Consgineename = data.consignee?.name ?: "",
            Consgineephone = data.consignee?.phone ?: "",
            Consigneeaddress = data.consignee?.address ?: "",
            ConsigneeGstin = data.consignee?.gstin ?: "",
            Consigneestate = consigneeState
        )

        val customer = CustomerFormState(
            name = data.customer?.name ?: "",
            phone = data.customer?.phone ?: "",
            address = data.customer?.address ?: "",
            gstin = data.customer?.gstin ?: "",
            state = buyerState,
            isSameAsBuyer = data.customer.isSameParty(data.consignee),
            consigneeState = consignee
        )

        return InvoiceFormState(
            step = InvoiceStep.CUSTOMER,
            customer = customer,
            order = OrderFormState(
                invoiceNumber = data.invoice.invoiceNumber,
                invoiceDate = data.invoice.invoiceDate,
                challanNumber = data.invoice.challanNumber,
                challanDate = data.invoice.challanDate,
                poNumber = data.invoice.poNumber,
                poDate = data.invoice.poDate,
                transportation = data.invoice.transportation,
                weightApprox = data.invoice.weightApprox,
                challanFollowsInvoice = data.invoice.challanNumber == data.invoice.invoiceNumber
            ),
            stateList = stateList,
            items = data.items.map { it.toDomain() },
            charges = data.charges.map { it.toDomain() },
            selectedTax = data.invoice.selectedTax,
            subtotal = data.invoice.subtotal,
            tax = data.invoice.tax,
            isRoundOffEnabled = data.invoice.isRoundOffEnabled,
            roundOffAmount = data.invoice.roundOffAmount,
            total = data.invoice.total
        )
    }

    private fun List<StateModel>.resolveState(
        stateId: String?,
        stateName: String?
    ): StateModel? {

        return firstOrNull { it.stateCode == stateId }
            ?: stateName
                ?.takeIf { it.isNotBlank() }
                ?.let { StateModel(it, stateId ?: "") }
    }

    /** "Same as buyer" checkbox ko wapas on dikhane ke liye. */
    private fun CustomerEntity?.isSameParty(consignee: ConsigneeEntity?): Boolean {

        if (this == null || consignee == null) return false

        return name == consignee.name &&
                phone == consignee.phone &&
                address == consignee.address &&
                gstin == consignee.gstin &&
                stateId == consignee.stateId
    }

    fun InvoiceItemEntity.toDomain() = InvoiceItem(
        name = name,
        qty = qty,
        price = price,
        unit = unit,
        hsn = hsn
    )

    fun CustomerFormState.toEntity() = CustomerEntity(
        name = name,
        phone = phone,
        address = address,
        gstin = gstin,
        stateId = state?.stateCode ?: "",
        stateName = state?.stateName ?: ""
    )

    fun CustomerEntity.toSuggestion() = CustomerSuggestion(
        id = id,
        name = name,
        phone = phone,
        address = address,
        gstin = gstin,
        stateId = stateId,
        stateName = stateName
    )

    fun ConsigneeFormState.toEntity() = ConsigneeEntity(
        name = Consgineename,
        phone = Consgineephone,
        address = Consigneeaddress,
        gstin = ConsigneeGstin,
        stateId = Consigneestate?.stateCode ?: "",
        stateName = Consigneestate?.stateName ?: ""
    )

    fun InvoiceItem.toEntity(invoiceId: Int) = InvoiceItemEntity(
        invoiceId = invoiceId,
        name = name,
        qty = qty,
        price = price,
        unit = unit,
        hsn = hsn
    )


    fun InvoiceChargeEntity.toDomain() = AdditionalCharge(type = type, amount = amount)

    fun AdditionalCharge.toEntity(invoiceId: Int) = InvoiceChargeEntity(
        invoiceId = invoiceId,
        type = type,
        amount = amount
    )


    // FOR VIEWLIST SCREEN

    fun InvoiceEntity.toDomain(): Invoice {
        return Invoice(
            id = id,
            invoiceNumber = invoiceNumber,
            invoiceDate = invoiceDate,
            totalAmount = total,
        )
    }
}