package com.salesmanager.shop.model.shoppingcart;

import com.salesmanager.shop.model.entity.ShopEntity;

public class ReadableShoppingCartAttribute extends ShopEntity {

	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;

	private Long productAttributeId;
	private ReadableShoppingCartAttributeOption option;
	private ReadableShoppingCartAttributeOptionValue optionValue;

	public Long getProductAttributeId() {
		return productAttributeId;
	}
	public void setProductAttributeId(Long productAttributeId) {
		this.productAttributeId = productAttributeId;
	}
	
	public ReadableShoppingCartAttributeOption getOption() {
		return option;
	}
	public void setOption(ReadableShoppingCartAttributeOption option) {
		this.option = option;
	}
	public ReadableShoppingCartAttributeOptionValue getOptionValue() {
		return optionValue;
	}
	public void setOptionValue(ReadableShoppingCartAttributeOptionValue optionValue) {
		this.optionValue = optionValue;
	}
}
